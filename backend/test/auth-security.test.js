const { test, before } = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const bcrypt = require('bcryptjs');

const SRC = path.join(__dirname, '..', 'src');
const { normalizarTelefonoPeru, validarTelefonoPeru } = require(path.join(SRC, 'utils', 'phoneValidator.js'));
const { docToUsuario, usuarioToFirestoreFields } = require(path.join(SRC, 'data', 'usuariosStore.js'));

function stub(rel, exportsObj) {
    const resolved = require.resolve(path.join(SRC, rel));
    require.cache[resolved] = { id: resolved, filename: resolved, loaded: true, exports: exportsObj };
}

let usersDb = [];
let lastUpdated = null;
let verifiedKeys = new Set();
let validOtps = new Map();
let ctrl;

function invokeController(fn, { body = {}, params = {}, query = {} } = {}) {
    let codigo;
    let respuesta;
    const res = {
        status(c) { codigo = c; return res; },
        json(j) { respuesta = j; return res; }
    };
    return fn({ body, params, query }, res).then(() => ({ codigo, respuesta }));
}

before(() => {
    console.log = console.warn = console.error = () => {};

    stub('data/usuariosStore.js', {
        obtenerPorCorreoAsync: async correo => {
            const c = String(correo || '').trim().toLowerCase();
            return usersDb.find(u => (u.correo || '').toLowerCase() === c);
        },
        obtenerPorDniAsync: async dni => {
            const d = String(dni || '').trim();
            return usersDb.find(u => String(u.dni || '').trim() === d);
        },
        guardarNuevo: async u => {
            usersDb.push(u);
            return u;
        },
        actualizarUsuario: async (clave, datos) => {
            lastUpdated = { clave, datos };
            const c = String(clave || '').trim().toLowerCase();
            const idx = usersDb.findIndex(u => (u.correo || '').toLowerCase() === c || u.dni === c);
            if (idx === -1) return null;
            const merged = { ...usersDb[idx], ...datos };
            if (datos.limpiarContrasenaPlana) {
                delete merged.contrasena;
                delete merged.password;
                delete merged.limpiarContrasenaPlana;
            }
            usersDb[idx] = merged;
            return merged;
        }
    });

    stub('data/otpStore.js', {
        estaVerificado: key => verifiedKeys.has(key),
        consumirOtp: key => {
            verifiedKeys.delete(key);
            validOtps.delete(key);
        },
        guardarOtp: key => {
            const codigo = '123456';
            validOtps.set(key, codigo);
            return { codigo, expiresAt: Date.now() + 60000 };
        },
        verificarOtp: (key, codigo) => {
            if (validOtps.get(key) === codigo) return { valido: true };
            return { valido: false, mensaje: 'Código inválido' };
        },
        marcarVerificado: key => verifiedKeys.add(key)
    });

    stub('services/emailService.js', {
        enviarCodigoVerificacionRegistro: async () => {},
        enviarCodigoRecuperacion: async () => {}
    });

    ctrl = require(path.join(SRC, 'controllers', 'auth.controller.js'));
});

test('phoneValidator acepta celulares reales y normaliza +51', () => {
    assert.deepEqual(validarTelefonoPeru('945182736'), { valido: true, telefono: '945182736', mensaje: null });
    assert.deepEqual(validarTelefonoPeru('+51 945 182 736'), { valido: true, telefono: '945182736', mensaje: null });
    assert.equal(normalizarTelefonoPeru('+51945182736'), '945182736');
});

test('phoneValidator rechaza repetidos, secuencias, alternados, emergencias y longitudes inválidas', () => {
    for (const fake of ['', '105', '116', '911', '845182736', '94518273', '999999999', '900000000', '912345678', '987654321', '909090909', '912121212']) {
        assert.equal(validarTelefonoPeru(fake).valido, false, `Debió rechazar ${fake}`);
    }
});

test('usuarioToFirestoreFields sube passwordHash y nunca texto plano; limpia legacy si se indica', () => {
    const fields = usuarioToFirestoreFields({
        id: 'usr_1',
        dni: '71234567',
        nombreCompleto: 'Vecino Real',
        correo: 'vecino@test.pe',
        telefono: '945182736',
        passwordHash: '$2b$10$hash_ejemplo',
        contrasena: 'NoDebeSubirseEnTextoPlano'
    });
    assert.equal(fields.passwordHash.stringValue, '$2b$10$hash_ejemplo');
    assert.equal(fields.contrasena, undefined);
    assert.equal(fields.password, undefined);

    const patchFields = usuarioToFirestoreFields({
        passwordHash: '$2b$10$nuevo',
        limpiarContrasenaPlana: true
    }, true);
    assert.equal(patchFields.passwordHash.stringValue, '$2b$10$nuevo');
    assert.deepEqual(patchFields.contrasena, { nullValue: null });
    assert.deepEqual(patchFields.password, { nullValue: null });

    const parsed = docToUsuario({
        name: 'projects/x/databases/(default)/documents/usuarios/usr_1',
        fields: {
            correo: { stringValue: 'vecino@test.pe' },
            passwordHash: { stringValue: '$2b$10$hash_ejemplo' }
        }
    });
    assert.equal(parsed.passwordHash, '$2b$10$hash_ejemplo');
    assert.equal(parsed.contrasena, undefined);
});

test('registrar rechaza celulares falsos y guarda passwordHash sin texto plano', async () => {
    usersDb = [];
    verifiedKeys = new Set(['registro:nuevo@test.pe']);

    const bad = await invokeController(ctrl.registrar, {
        body: {
            dni: '71112223',
            nombreCompleto: 'Ana Torres',
            correo: 'nuevo@test.pe',
            telefono: '987654321',
            contrasena: 'Password123'
        }
    });
    assert.equal(bad.codigo, 400);
    assert.equal(usersDb.length, 0);

    const ok = await invokeController(ctrl.registrar, {
        body: {
            dni: '71112223',
            nombreCompleto: 'Ana Torres',
            correo: 'nuevo@test.pe',
            telefono: '+51 945 182 736',
            contrasena: 'Password123'
        }
    });
    assert.equal(ok.codigo, 201);
    assert.equal(usersDb.length, 1);
    assert.equal(usersDb[0].telefono, '945182736');
    assert.ok(usersDb[0].passwordHash.startsWith('$2'));
    assert.equal(usersDb[0].contrasena, undefined);
});

test('login valida con passwordHash y migra automáticamente cuentas legacy', async () => {
    const realHash = await bcrypt.hash('ClaveSegura1', 4);
    usersDb = [
        {
            id: 'usr_hash',
            correo: 'hash@test.pe',
            dni: '70000001',
            nombreCompleto: 'Con Hash',
            passwordHash: realHash
        },
        {
            id: 'usr_legacy',
            correo: 'legacy@test.pe',
            dni: '70000002',
            nombreCompleto: 'Legacy User',
            contrasena: 'LegacyPass1'
        }
    ];
    lastUpdated = null;

    const hashLogin = await invokeController(ctrl.login, {
        body: { correo: 'hash@test.pe', contrasena: 'ClaveSegura1' }
    });
    assert.equal(hashLogin.codigo, 200);

    const legacyLogin = await invokeController(ctrl.login, {
        body: { correo: 'legacy@test.pe', contrasena: 'LegacyPass1' }
    });
    assert.equal(legacyLogin.codigo, 200);
    assert.equal(lastUpdated.clave, 'legacy@test.pe');
    assert.ok(lastUpdated.datos.passwordHash.startsWith('$2'));
    assert.equal(lastUpdated.datos.limpiarContrasenaPlana, true);
    assert.equal(usersDb[1].contrasena, undefined);
});

test('restablecerContrasena guarda solo passwordHash y limpia campo plano', async () => {
    usersDb = [{ id: 'usr_rst', correo: 'rst@test.pe', dni: '70000003', contrasena: 'Vieja' }];
    validOtps.set('rst@test.pe', '123456');
    lastUpdated = null;

    const res = await invokeController(ctrl.restablecerContrasena, {
        body: { correo: 'rst@test.pe', codigo: '123456', nuevaContrasena: 'NuevaClave1' }
    });
    assert.equal(res.codigo, 200);
    assert.ok(lastUpdated.datos.passwordHash.startsWith('$2'));
    assert.equal(lastUpdated.datos.limpiarContrasenaPlana, true);
    assert.equal(lastUpdated.datos.contrasena, undefined);
    assert.equal(usersDb[0].contrasena, undefined);
});

test('actualizar bloquea teléfono propio o duplicado en contactosAuxilio', async () => {
    usersDb = [{ id: 'usr_upd', correo: 'upd@test.pe', dni: '70000004', telefono: '945182736' }];

    const ownPhoneAttempt = await invokeController(ctrl.actualizar, {
        body: {
            correo: 'upd@test.pe',
            contactosAuxilio: [{ nombre: 'Yo', telefono: '945182736', parentesco: 'Familiar' }]
        }
    });
    assert.equal(ownPhoneAttempt.codigo, 400);

    const dupPhoneAttempt = await invokeController(ctrl.actualizar, {
        body: {
            correo: 'upd@test.pe',
            contactosAuxilio: [
                { nombre: 'C1', telefono: '954321876', parentesco: 'Familiar' },
                { nombre: 'C2', telefono: '+51 954 321 876', parentesco: 'Vecino' }
            ]
        }
    });
    assert.equal(dupPhoneAttempt.codigo, 400);

    const validUpdate = await invokeController(ctrl.actualizar, {
        body: {
            correo: 'upd@test.pe',
            contactosAuxilio: [{ nombre: 'Mamá', telefono: '+51 954 321 876', parentesco: 'Madre' }]
        }
    });
    assert.equal(validUpdate.codigo, 200);
    assert.equal(usersDb[0].contactosAuxilio[0].telefono, '954321876');
});
