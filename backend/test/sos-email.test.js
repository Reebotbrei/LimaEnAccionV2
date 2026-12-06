// Tests del aviso SOS por correo (POST /api/v1/reportes con esSos).
// Usa dependencias simuladas: no envía correos reales ni toca Firestore.
// Ejecutar: npm test
const { test, before } = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const os = require('os');
const fs = require('fs');

const SRC = path.join(__dirname, '..', 'src');

function stub(rel, exportsObj) {
    const resolved = require.resolve(path.join(SRC, rel));
    require.cache[resolved] = { id: resolved, filename: resolved, loaded: true, exports: exportsObj };
}

let enviados = [];
let demoraMs = 0;
let ultimoGuardado = null;
let ctrl;

before(() => {
    console.log = console.warn = () => {}; // el reporter de node:test usa stdout
    process.env.SEGUIMIENTOS_FILE = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'seg-')), 'seguimientos.json');
    stub('services/emailService.js', {
        enviarAlertaSosContacto: (to, _nombre, _ciudadano, telefono) =>
            new Promise(resolve => setTimeout(() => { enviados.push({ to, telefono }); resolve(); }, demoraMs))
    });
    stub('data/reportesStore.js', { guardarNuevo: async r => (ultimoGuardado = r) });
    stub('data/usuariosStore.js', { obtenerPorCorreoAsync: async () => null });
    process.env.SMTP_PASS = 'test';
    ctrl = require(path.join(SRC, 'controllers', 'reportes.controller.js'));
});

const contactos = (n, prefijo = 'c') =>
    Array.from({ length: n }, (_, i) => ({ nombre: `Contacto ${i}`, correo: `${prefijo}${i}@test.pe` }));

async function enviarSos(body) {
    let respuesta;
    let codigo;
    const res = {
        status(c) { codigo = c; return res; },
        json(j) { respuesta = j; return res; }
    };
    const inicio = Date.now();
    await ctrl.crearReporte(
        { body: { tipo: 'SOS', esSos: true, latitud: -12.0, longitud: -77.0, ...body }, headers: {}, protocol: 'https', get: () => 'test.local' },
        res
    );
    return { codigo, respuesta, ms: Date.now() - inicio };
}

test('avisa como máximo a 5 contactos por SOS', async () => {
    demoraMs = 0; enviados = [];
    const { codigo, respuesta } = await enviarSos({ id: 'sos_max', usuarioId: 'max@x.pe', contactosSos: contactos(8) });
    assert.equal(codigo, 201);
    assert.equal(respuesta.notificaciones.totalConCorreo, 5);
    assert.equal(enviados.length, 5);
});

test('el teléfono va en el correo pero no se publica si el usuario no lo permitió', async () => {
    demoraMs = 0; enviados = [];
    await enviarSos({ id: 'sos_tel', usuarioId: 'tel@x.pe', contactosSos: contactos(1), telefonoContactoSos: '999111222' });
    assert.equal(ultimoGuardado.usuarioTelefono, null);
    assert.equal(enviados[0].telefono, '999111222');
});

test('reintentar el mismo SOS no reenvía correos', async () => {
    demoraMs = 0; enviados = [];
    await enviarSos({ id: 'sos_dup', usuarioId: 'dup@x.pe', contactosSos: contactos(2) });
    assert.equal(enviados.length, 2);

    enviados = [];
    const { respuesta } = await enviarSos({ id: 'sos_dup', usuarioId: 'dup@x.pe', contactosSos: contactos(2) });
    assert.equal(enviados.length, 0);
    assert.equal(respuesta.notificaciones.duplicado, true);
    assert.equal(respuesta.notificaciones.correosEnviados, 2);
});

test('si el correo tarda, responde a tiempo y termina de enviar en segundo plano', async () => {
    demoraMs = 4500; enviados = [];
    const { respuesta, ms } = await enviarSos({ id: 'sos_lento', usuarioId: 'lento@x.pe', contactosSos: contactos(2) });
    assert.ok(ms < 4000, `respondió en ${ms} ms`);
    assert.equal(respuesta.notificaciones.correosPendientes, 2);

    await new Promise(r => setTimeout(r, 2000));
    assert.equal(enviados.length, 2);
});

test('limita a 3 SOS con correo por usuario cada 10 minutos', async () => {
    demoraMs = 0;
    for (let i = 0; i < 3; i++) {
        await enviarSos({ id: `sos_lim_${i}`, usuarioId: 'limite@x.pe', contactosSos: contactos(1) });
    }
    enviados = [];
    const { respuesta } = await enviarSos({ id: 'sos_lim_3', usuarioId: 'limite@x.pe', contactosSos: contactos(1) });
    assert.equal(respuesta.notificaciones.limiteAlcanzado, true);
    assert.equal(enviados.length, 0);
});

test('descarta correos inválidos o demasiado largos', async () => {
    demoraMs = 0; enviados = [];
    const { respuesta } = await enviarSos({
        id: 'sos_val',
        usuarioId: 'val@x.pe',
        contactosSos: [{ correo: 'no-es-correo' }, { correo: `${'x'.repeat(260)}@a.pe` }, { correo: 'OK@A.pe' }]
    });
    assert.equal(respuesta.notificaciones.totalConCorreo, 1);
    assert.deepEqual(enviados.map(e => e.to), ['ok@a.pe']);
});

test('un reporte normal (no SOS) no envía correos', async () => {
    demoraMs = 0; enviados = [];
    const { respuesta } = await enviarSos({ id: 'rep_normal', esSos: false, usuarioId: 'n@x.pe', contactosSos: contactos(2) });
    assert.equal(respuesta.notificaciones, undefined);
    assert.equal(enviados.length, 0);
});
