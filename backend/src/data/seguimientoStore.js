/**
 * Seguimiento en vivo de un SOS.
 * Cada SOS recibe un token aleatorio (no adivinable) que da acceso de solo lectura a su ubicación
 * en /seguimiento/:token. Solo quien tiene el token puede ver o actualizar la posición.
 * Se guarda en memoria y en disco (seguimientos.json) para sobrevivir reinicios de Azure.
 */
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const FILE_PATH = process.env.SEGUIMIENTOS_FILE || path.join(__dirname, 'seguimientos.json');
const DURACION_MAX_MS = 3 * 60 * 60 * 1000;   // un seguimiento se cierra solo a las 3 h
const CONSERVAR_MS = 24 * 60 * 60 * 1000;     // y se borra a las 24 h
const MAX_PUNTOS_RUTA = 120;

let seguimientos = cargar(); // token -> seguimiento

function cargar() {
    try {
        if (!fs.existsSync(FILE_PATH)) return new Map();
        const arr = JSON.parse(fs.readFileSync(FILE_PATH, 'utf-8') || '[]');
        return new Map(arr.map(s => [s.token, s]));
    } catch (e) {
        console.warn('[SEGUIMIENTO] No se pudo leer seguimientos.json:', e.message);
        return new Map();
    }
}

function persistir() {
    try {
        fs.writeFileSync(FILE_PATH, JSON.stringify([...seguimientos.values()]), 'utf-8');
    } catch (e) {
        console.warn('[SEGUIMIENTO] No se pudo escribir seguimientos.json:', e.message);
    }
}

function limpiar(ahora = Date.now()) {
    let cambios = false;
    for (const [token, s] of seguimientos) {
        if (ahora - s.creadoEn > CONSERVAR_MS) { seguimientos.delete(token); cambios = true; }
        else if (s.activo && ahora - s.creadoEn > DURACION_MAX_MS) { s.activo = false; s.finalizadoEn = ahora; cambios = true; }
    }
    if (cambios) persistir();
}

function coordValida(lat, lng) {
    return Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
}

/** Crea (o devuelve, si es un reintento del mismo SOS) el seguimiento de un SOS. */
function crear({ sosId, autorId, nombre, latitud, longitud }) {
    limpiar();
    for (const s of seguimientos.values()) {
        if (s.sosId === sosId) return s;
    }
    const ahora = Date.now();
    const s = {
        token: crypto.randomBytes(18).toString('base64url'),
        sosId: String(sosId),
        autorId: String(autorId || ''),
        nombre: String(nombre || 'Ciudadano').slice(0, 80),
        latitud: Number(latitud),
        longitud: Number(longitud),
        precision: null,
        actualizadoEn: ahora,
        creadoEn: ahora,
        activo: true,
        finalizadoEn: null,
        ruta: coordValida(Number(latitud), Number(longitud)) ? [[Number(latitud), Number(longitud), ahora]] : []
    };
    seguimientos.set(s.token, s);
    persistir();
    return s;
}

function obtener(token) {
    limpiar();
    return seguimientos.get(String(token || '')) || null;
}

/** Actualiza la posición. Exige que el token corresponda a ese SOS. */
function actualizarUbicacion(sosId, token, { latitud, longitud, precision }) {
    const s = obtener(token);
    if (!s || s.sosId !== String(sosId)) return { error: 'no_encontrado' };
    if (!s.activo) return { error: 'finalizado' };
    const lat = Number(latitud), lng = Number(longitud);
    if (!coordValida(lat, lng)) return { error: 'coordenadas_invalidas' };

    const ahora = Date.now();
    s.latitud = lat;
    s.longitud = lng;
    s.precision = Number.isFinite(Number(precision)) ? Math.round(Number(precision)) : null;
    s.actualizadoEn = ahora;
    s.ruta.push([lat, lng, ahora]);
    if (s.ruta.length > MAX_PUNTOS_RUTA) s.ruta.splice(0, s.ruta.length - MAX_PUNTOS_RUTA);
    persistir();
    return { seguimiento: s };
}

function finalizar(sosId, token) {
    const s = obtener(token);
    if (!s || s.sosId !== String(sosId)) return { error: 'no_encontrado' };
    if (s.activo) {
        s.activo = false;
        s.finalizadoEn = Date.now();
        persistir();
    }
    return { seguimiento: s };
}

/** Datos públicos (sin correo del autor ni token). */
function vistaPublica(s) {
    return {
        nombre: s.nombre,
        latitud: s.latitud,
        longitud: s.longitud,
        precision: s.precision,
        actualizadoEn: new Date(s.actualizadoEn).toISOString(),
        creadoEn: new Date(s.creadoEn).toISOString(),
        activo: s.activo,
        finalizadoEn: s.finalizadoEn ? new Date(s.finalizadoEn).toISOString() : null,
        ruta: s.ruta.map(([lat, lng]) => [lat, lng])
    };
}

/** Solo para tests. */
function _reiniciar() {
    seguimientos = new Map();
}

module.exports = { crear, obtener, actualizarUbicacion, finalizar, vistaPublica, _reiniciar };
