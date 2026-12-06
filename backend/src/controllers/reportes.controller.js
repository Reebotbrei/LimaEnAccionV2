const reportesStore = require('../data/reportesStore');
const emailService = require('../services/emailService');
const usuariosStore = require('../data/usuariosStore');
const seguimientoStore = require('../data/seguimientoStore');
const { urlSeguimiento } = require('./seguimiento.controller');

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

// Límites del aviso SOS por correo (evitan esperas largas, correos repetidos y abuso de la cuenta SMTP)
const MAX_DESTINATARIOS_SOS = 5;              // contactos avisados por SOS
const ESPERA_MAX_CORREOS_MS = 3000;           // la app espera ~6 s: respondemos antes y el resto sigue en segundo plano
const VENTANA_DEDUPE_MS = 6 * 60 * 60 * 1000; // un mismo SOS (reintentos) no vuelve a enviar correos durante 6 h
const MAX_SOS_POR_VENTANA = 3;                // SOS con correo por usuario...
const VENTANA_LIMITE_MS = 10 * 60 * 1000;     // ...cada 10 minutos

const sosNotificados = new Map(); // sosId -> { creadoEn, stats }
const sosPorUsuario = new Map();  // autorId -> [timestamps]

function limpiarRegistrosSos(ahora) {
    for (const [id, reg] of sosNotificados) {
        if (ahora - reg.creadoEn > VENTANA_DEDUPE_MS) sosNotificados.delete(id);
    }
    for (const [autor, marcas] of sosPorUsuario) {
        const vigentes = marcas.filter(t => ahora - t < VENTANA_LIMITE_MS);
        if (vigentes.length) sosPorUsuario.set(autor, vigentes); else sosPorUsuario.delete(autor);
    }
}

function resumen(stats, extra = {}) {
    return {
        correosEnviados: stats.enviados,
        correosFallidos: stats.fallidos,
        correosPendientes: Math.max(0, stats.total - stats.enviados - stats.fallidos),
        totalConCorreo: stats.total,
        ...extra
    };
}

async function notificarContactosSosPorCorreo({
    sosId,
    contactosBody,
    autorId,
    autorNombre,
    telefonoCiudadano,
    descripcion,
    latitud,
    longitud,
    seguimientoUrl
}) {
    const ahora = Date.now();
    limpiarRegistrosSos(ahora);

    // Reintento del mismo SOS: no reenviar, devolver el estado del primer envío
    const previo = sosNotificados.get(sosId);
    if (previo) {
        console.log(`[SOS EMAIL] SOS ${sosId} ya notificado; se omite reenvío.`);
        return resumen(previo.stats, { duplicado: true });
    }

    let candidatos = Array.isArray(contactosBody) && contactosBody.length > 0 ? contactosBody : [];

    if (candidatos.length === 0 && autorId && autorId !== 'anonimo') {
        try {
            const usuario = await usuariosStore.obtenerPorCorreoAsync(autorId);
            if (usuario && Array.isArray(usuario.contactosAuxilio)) {
                candidatos = usuario.contactosAuxilio;
            }
        } catch (err) {
            console.warn('[SOS EMAIL] No se pudo consultar contactos en usuariosStore:', err.message);
        }
    }

    const unicosPorCorreo = new Map();
    for (const c of candidatos) {
        if (!c || typeof c !== 'object') continue;
        const correoNorm = String(c.correo || c.email || '').trim().toLowerCase();
        if (correoNorm.length > 254 || !EMAIL_REGEX.test(correoNorm) || unicosPorCorreo.has(correoNorm)) continue;
        unicosPorCorreo.set(correoNorm, {
            correo: correoNorm,
            nombre: String(c.nombre || '').trim().slice(0, 80)
        });
        if (unicosPorCorreo.size >= MAX_DESTINATARIOS_SOS) break;
    }

    const destinatarios = Array.from(unicosPorCorreo.values());
    if (destinatarios.length === 0) {
        return { correosEnviados: 0, correosFallidos: 0, correosPendientes: 0, totalConCorreo: 0 };
    }

    if (!process.env.SMTP_PASS) {
        console.warn(`[SOS EMAIL] SMTP_PASS no configurado; se omitió el envío de ${destinatarios.length} correo(s) SOS.`);
        return { correosEnviados: 0, correosFallidos: destinatarios.length, correosPendientes: 0, totalConCorreo: destinatarios.length };
    }

    // Límite por usuario para que la API no sirva para enviar correos masivos
    const claveUsuario = String(autorId || 'desconocido').toLowerCase();
    const marcas = sosPorUsuario.get(claveUsuario) || [];
    if (marcas.length >= MAX_SOS_POR_VENTANA) {
        console.warn(`[SOS EMAIL] Límite de SOS con correo alcanzado para ${claveUsuario}.`);
        return { correosEnviados: 0, correosFallidos: 0, correosPendientes: 0, totalConCorreo: destinatarios.length, limiteAlcanzado: true };
    }
    marcas.push(ahora);
    sosPorUsuario.set(claveUsuario, marcas);

    const stats = { total: destinatarios.length, enviados: 0, fallidos: 0 };
    sosNotificados.set(sosId, { creadoEn: ahora, stats });

    const envios = destinatarios.map(c =>
        emailService.enviarAlertaSosContacto(
            c.correo,
            c.nombre,
            autorNombre,
            telefonoCiudadano,
            descripcion,
            latitud,
            longitud,
            seguimientoUrl
        ).then(
            () => { stats.enviados += 1; },
            err => {
                stats.fallidos += 1;
                console.warn(`[SOS EMAIL] Error enviando a ${c.correo}:`, err?.message || err);
            }
        )
    );

    // Esperamos como máximo ESPERA_MAX_CORREOS_MS; los envíos lentos terminan en segundo plano
    const todos = Promise.all(envios).then(() => {
        console.log(`[SOS EMAIL] SOS ${sosId}: ${stats.enviados}/${stats.total} correos enviados.`);
    });
    await Promise.race([todos, new Promise(resolve => setTimeout(resolve, ESPERA_MAX_CORREOS_MS))]);

    return resumen(stats);
}

// GET /api/v1/reportes - Retorna la lista de incidentes activos
exports.listarReportes = async (req, res) => {
    try {
        const reportes = await reportesStore.obtenerActivosAsync();
        res.status(200).json({
            status: "success",
            total: reportes.length,
            data: reportes
        });
    } catch (error) {
        console.error("[BACKEND ERROR] Error al obtener reportes:", error.message);
        res.status(500).json({
            status: "error",
            message: "Error al recuperar los reportes del servidor: " + error.message
        });
    }
};

// POST /api/v1/reportes - Registra y persiste un nuevo reporte en Firestore y disco
exports.crearReporte = async (req, res) => {
    try {
        const { id, tipo, titulo, descripcion, latitud, longitud, fotoUrl, esSos, usuarioId, usuarioNombre, esAnonimo, usuarioTelefono, telefonoContactoSos, contactosSos } = req.body;

        if (!tipo) {
            return res.status(400).json({
                status: "error",
                message: "El campo 'tipo' es obligatorio"
            });
        }

        // Título descriptivo automático si la vista solo envió descripción
        const tituloFinal = titulo && titulo.trim() !== "" 
            ? titulo 
            : `Incidente de ${tipo}`;

        const ahora = new Date();
        const venceEn = new Date(ahora.getTime() + 12 * 60 * 60 * 1000); // +12 horas (US-06)

        const esAnonimoBool = Boolean(esAnonimo);
        const autorId = esAnonimoBool ? "anonimo" : (usuarioId || req.headers['x-user-id'] || "vecino@limaenaccion.pe");
        const autorNombre = esAnonimoBool ? "Vecino Anónimo" : (usuarioNombre || "Vecino de Lima");
        const idFinal = id || req.body._id || `rep_${Date.now()}`;

        const nuevoReporte = {
            id: idFinal,
            usuarioId: autorId,
            usuarioNombre: autorNombre,
            esAnonimo: esAnonimoBool,
            usuarioTelefono: esAnonimoBool ? null : (usuarioTelefono || null),
            tipo: tipo.toUpperCase(),
            titulo: tituloFinal,
            descripcion: descripcion || "",
            latitud: typeof latitud === 'number' ? latitud : parseFloat(latitud) || -12.019542,
            longitud: typeof longitud === 'number' ? longitud : parseFloat(longitud) || -77.014231,
            fotoUrl: fotoUrl || null,
            estado: "REPORTADO",
            esSos: Boolean(esSos),
            creadoEn: ahora.toISOString(),
            venceEn: venceEn.toISOString()
        };

        // Persistir en Firestore y en disco (reportes.json)
        const reporteGuardado = await reportesStore.guardarNuevo(nuevoReporte);

        console.log(`[BACKEND] ✅ Nuevo reporte persistido: ${reporteGuardado.id} - ${reporteGuardado.titulo} (Autor: ${autorId})`);

        let notificaciones = null;
        let seguimiento = null;
        if (nuevoReporte.esSos) {
            // Enlace de ubicación en vivo (un reintento del mismo SOS reutiliza el mismo token)
            const s = seguimientoStore.crear({
                sosId: reporteGuardado.id,
                autorId,
                nombre: autorNombre,
                latitud: nuevoReporte.latitud,
                longitud: nuevoReporte.longitud
            });
            seguimiento = { token: s.token, url: urlSeguimiento(req, s.token) };
            try {
                notificaciones = await notificarContactosSosPorCorreo({
                    sosId: reporteGuardado.id,
                    contactosBody: contactosSos,
                    autorId,
                    autorNombre,
                    // El teléfono va en el correo a los contactos aunque no se publique en el reporte
                    telefonoCiudadano: telefonoContactoSos || nuevoReporte.usuarioTelefono,
                    descripcion: nuevoReporte.descripcion,
                    latitud: nuevoReporte.latitud,
                    longitud: nuevoReporte.longitud,
                    seguimientoUrl: seguimiento.url
                });
            } catch (notifyErr) {
                console.warn('[SOS EMAIL] Error inesperado en notificación SOS:', notifyErr.message);
                notificaciones = { correosEnviados: 0, correosFallidos: 0, correosPendientes: 0, totalConCorreo: 0 };
            }
        }

        const payload = {
            status: "success",
            message: "Reporte registrado exitosamente",
            data: reporteGuardado
        };
        if (notificaciones) {
            payload.notificaciones = notificaciones;
        }
        if (seguimiento) {
            payload.seguimiento = seguimiento;
        }

        res.status(201).json(payload);
    } catch (error) {
        console.error("[BACKEND ERROR] Error al crear reporte:", error.message);
        res.status(500).json({
            status: "error",
            message: "Error interno al persistir el reporte: " + error.message
        });
    }
};

// PUT /api/v1/reportes/:id - Actualizar reporte existente
exports.actualizarReporte = async (req, res) => {
    try {
        const { id } = req.params;
        const datos = req.body || {};

        const actualizado = await reportesStore.actualizar(id, datos);
        if (!actualizado) {
            return res.status(404).json({
                status: "error",
                message: `Reporte con ID ${id} no encontrado`
            });
        }

        res.status(200).json({
            status: "success",
            message: "Reporte actualizado correctamente",
            data: actualizado
        });
    } catch (error) {
        console.error("[BACKEND ERROR] Error al actualizar reporte:", error.message);
        res.status(500).json({
            status: "error",
            message: "Error al actualizar reporte: " + error.message
        });
    }
};

// DELETE /api/v1/reportes/:id - Eliminar reporte
exports.eliminarReporte = async (req, res) => {
    try {
        const { id } = req.params;

        const eliminado = await reportesStore.eliminar(id);
        if (!eliminado) {
            return res.status(404).json({
                status: "error",
                message: `Reporte con ID ${id} no encontrado`
            });
        }

        res.status(200).json({
            status: "success",
            message: "Reporte eliminado exitosamente"
        });
    } catch (error) {
        console.error("[BACKEND ERROR] Error al eliminar reporte:", error.message);
        res.status(500).json({
            status: "error",
            message: "Error al eliminar reporte: " + error.message
        });
    }
};
