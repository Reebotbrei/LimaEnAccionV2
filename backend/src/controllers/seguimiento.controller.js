const fs = require('fs');
const path = require('path');
const seguimientoStore = require('../data/seguimientoStore');
const reportesStore = require('../data/reportesStore');

const VISTA_SEGUIMIENTO = fs.readFileSync(path.join(__dirname, '..', 'views', 'seguimiento.html'), 'utf8');

// La posición del reporte SOS en Firestore (mapa de vecinos) se refresca como máximo cada 30 s
const INTERVALO_SYNC_REPORTE_MS = 30 * 1000;
const ultimaSyncReporte = new Map(); // sosId -> timestamp

function baseUrl(req) {
    if (process.env.PUBLIC_BASE_URL) return process.env.PUBLIC_BASE_URL.replace(/\/+$/, '');
    const proto = String(req.headers['x-forwarded-proto'] || req.protocol || 'https').split(',')[0].trim();
    return `${proto}://${req.get('host')}`;
}

function urlSeguimiento(req, token) {
    return `${baseUrl(req)}/seguimiento/${token}`;
}

const MENSAJES_ERROR = {
    no_encontrado: [404, 'Seguimiento no encontrado'],
    finalizado: [409, 'El seguimiento de este SOS ya terminó'],
    coordenadas_invalidas: [400, 'Coordenadas inválidas']
};

function responderError(res, codigo) {
    const [status, message] = MENSAJES_ERROR[codigo] || [400, 'Solicitud inválida'];
    return res.status(status).json({ status: 'error', message });
}

async function sincronizarReporte(sosId, latitud, longitud) {
    const ahora = Date.now();
    if (ahora - (ultimaSyncReporte.get(sosId) || 0) < INTERVALO_SYNC_REPORTE_MS) return;
    ultimaSyncReporte.set(sosId, ahora);
    try {
        const existente = reportesStore.obtenerPorId(sosId);
        if (existente) await reportesStore.guardarNuevo({ ...existente, latitud, longitud });
    } catch (e) {
        console.warn('[SEGUIMIENTO] No se pudo actualizar la posición del reporte:', e.message);
    }
}

// POST /api/v1/reportes/:id/ubicacion  { token, latitud, longitud, precision }
exports.actualizarUbicacion = async (req, res) => {
    const { token, latitud, longitud, precision } = req.body || {};
    const r = seguimientoStore.actualizarUbicacion(req.params.id, token, { latitud, longitud, precision });
    if (r.error) return responderError(res, r.error);
    sincronizarReporte(r.seguimiento.sosId, r.seguimiento.latitud, r.seguimiento.longitud);
    return res.json({ status: 'success', message: 'Ubicación actualizada' });
};

// POST /api/v1/reportes/:id/finalizar  { token }
exports.finalizar = async (req, res) => {
    const r = seguimientoStore.finalizar(req.params.id, (req.body || {}).token);
    if (r.error) return responderError(res, r.error);
    console.log(`[SEGUIMIENTO] ⏹️ Seguimiento del SOS ${r.seguimiento.sosId} finalizado`);
    return res.json({ status: 'success', message: 'Seguimiento finalizado' });
};

function cabecerasPrivadas(res) {
    res.set('Cache-Control', 'no-store');
    res.set('X-Robots-Tag', 'noindex, nofollow');
    // Los servidores de mapas solo ven el dominio, nunca la ruta con el token
    res.set('Referrer-Policy', 'strict-origin-when-cross-origin');
}

// GET /seguimiento/:token  (página pública para los contactos)
exports.pagina = (req, res) => {
    cabecerasPrivadas(res);
    const googleMapsKey = (
        process.env.GOOGLE_MAPS_JS_KEY ||
        process.env.GOOGLE_MAPS_API_KEY ||
        'AIzaSyBXsXR4azhzHnmdfRR19ZYVZA8Nkl6qjWE'
    ).trim();
    const html = VISTA_SEGUIMIENTO.replace(/\{\{GOOGLE_MAPS_KEY\}\}/g, encodeURIComponent(googleMapsKey));
    res.type('html').send(html);
};

// GET /seguimiento/:token/datos  (la página lo consulta cada pocos segundos)
exports.datos = (req, res) => {
    cabecerasPrivadas(res);
    const s = seguimientoStore.obtener(req.params.token);
    if (!s) return res.status(404).json({ status: 'error', message: 'Seguimiento no encontrado o vencido' });
    return res.json({ status: 'success', data: seguimientoStore.vistaPublica(s) });
};

exports.urlSeguimiento = urlSeguimiento;
