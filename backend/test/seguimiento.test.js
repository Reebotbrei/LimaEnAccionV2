// Tests del seguimiento en vivo del SOS, levantando la app Express real con dependencias simuladas
// (no toca Firestore ni envía correos).
const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const os = require('os');
const fs = require('fs');

const SRC = path.join(__dirname, '..', 'src');
const stub = (rel, exp) => {
    const p = require.resolve(path.join(SRC, rel));
    require.cache[p] = { id: p, filename: p, loaded: true, exports: exp };
};

let server, base;
const API_KEY = 'clave-de-prueba';
const guardados = new Map();
const correos = [];

before(async () => {
    console.log = console.warn = console.error = () => {}; // el reporter de node:test usa stdout
    process.env.API_KEY = API_KEY;
    process.env.SMTP_PASS = 'test';
    process.env.SEGUIMIENTOS_FILE = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'seg-')), 'seguimientos.json');
    stub('data/reportesStore.js', {
        guardarNuevo: async r => { guardados.set(r.id, r); return r; },
        obtenerPorId: id => guardados.get(id),
        obtenerTodos: () => [...guardados.values()],
        obtenerTodosAsync: async () => [...guardados.values()]
    });
    stub('services/emailService.js', {
        enviarAlertaSosContacto: async (...args) => { correos.push(args); },
        enviarCodigoVerificacionRegistro: async () => {},
        enviarCodigoRecuperacion: async () => {}
    });
    const app = require(path.join(SRC, 'app.js'));
    await new Promise(r => { server = app.listen(0, r); });
    base = `http://127.0.0.1:${server.address().port}`;
});

after(() => server && server.close());

const post = (url, body, key = API_KEY) => fetch(base + url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...(key ? { 'x-api-key': key } : {}) },
    body: JSON.stringify(body)
});

async function crearSos(id) {
    const res = await post('/api/v1/reportes', {
        id, tipo: 'SOS', esSos: true, latitud: -12.05, longitud: -77.04,
        usuarioId: `${id}@x.pe`, usuarioNombre: 'Ana Pérez',
        contactosSos: [{ nombre: 'Luis', correo: 'luis@test.pe' }]
    });
    assert.equal(res.status, 201);
    return (await res.json()).seguimiento;
}

test('un SOS devuelve un enlace de seguimiento con token aleatorio y lo manda en el correo', async () => {
    const seg = await crearSos('sos_a');
    assert.match(seg.token, /^[A-Za-z0-9_-]{24}$/);
    assert.ok(seg.url.endsWith(`/seguimiento/${seg.token}`));
    assert.equal(correos.at(-1)[7], seg.url);
});

test('reintentar el mismo SOS devuelve el mismo enlace', async () => {
    const a = await crearSos('sos_b');
    const b = await crearSos('sos_b');
    assert.equal(a.token, b.token);
});

test('la ubicación se actualiza y la página pública la ve (sin correo del autor)', async () => {
    const seg = await crearSos('sos_c');
    const r = await post('/api/v1/reportes/sos_c/ubicacion', { token: seg.token, latitud: -12.06, longitud: -77.03, precision: 8 });
    assert.equal(r.status, 200);

    const datos = await (await fetch(`${base}/seguimiento/${seg.token}/datos`)).json();
    assert.equal(datos.data.latitud, -12.06);
    assert.equal(datos.data.precision, 8);
    assert.equal(datos.data.activo, true);
    assert.equal(datos.data.ruta.length, 2);
    assert.equal(JSON.stringify(datos).includes('sos_c@x.pe'), false);
    assert.equal(JSON.stringify(datos).includes(seg.token), false);

    const pagina = await fetch(`${base}/seguimiento/${seg.token}`);
    assert.equal(pagina.status, 200);
    assert.match(pagina.headers.get('x-robots-tag'), /noindex/);
    const html = await pagina.text();
    assert.match(html, /Ubicación en vivo/);
    assert.match(html, /maps\.googleapis\.com\/maps\/api\/js/);
    assert.equal(/openstreetmap|leaflet/i.test(html), false);
});

test('sin el token correcto no se puede mover la ubicación de otro SOS', async () => {
    const a = await crearSos('sos_d');
    const b = await crearSos('sos_e');
    const r = await post('/api/v1/reportes/sos_d/ubicacion', { token: b.token, latitud: 0, longitud: 0 });
    assert.equal(r.status, 404);
    const sinKey = await post('/api/v1/reportes/sos_d/ubicacion', { token: a.token, latitud: 1, longitud: 1 }, null);
    assert.equal(sinKey.status, 401);
});

test('coordenadas inválidas se rechazan', async () => {
    const seg = await crearSos('sos_f');
    const r = await post('/api/v1/reportes/sos_f/ubicacion', { token: seg.token, latitud: 200, longitud: 'x' });
    assert.equal(r.status, 400);
});

test('al finalizar, la página muestra la alerta terminada y no acepta más ubicaciones', async () => {
    const seg = await crearSos('sos_g');
    assert.equal((await post('/api/v1/reportes/sos_g/finalizar', { token: seg.token })).status, 200);
    const datos = await (await fetch(`${base}/seguimiento/${seg.token}/datos`)).json();
    assert.equal(datos.data.activo, false);
    const r = await post('/api/v1/reportes/sos_g/ubicacion', { token: seg.token, latitud: -12, longitud: -77 });
    assert.equal(r.status, 409);
});

test('un token inexistente devuelve 404', async () => {
    const r = await fetch(`${base}/seguimiento/noexiste123/datos`);
    assert.equal(r.status, 404);
});
