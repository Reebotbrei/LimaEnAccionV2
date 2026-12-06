const bcrypt = require('bcryptjs');
const usuariosStore = require('../data/usuariosStore');
const otpStore = require('../data/otpStore');
const emailService = require('../services/emailService');
const { normalizarTelefonoPeru, validarTelefonoPeru } = require('../utils/phoneValidator');

function claveRegistro(correo) {
    return 'registro:' + String(correo || '').trim().toLowerCase();
}

function sanitizarUsuario(usuario) {
    const { contrasena, password, passwordHash, ...usuarioPublico } = usuario;
    const uid = usuario.uid || usuario.id || `usr_${Date.now()}`;
    const fullName = usuario.fullName || usuario.nombreCompleto || '';
    const email = (usuario.email || usuario.correo || '').toLowerCase();
    const dni = usuario.dni || '';
    const gender = usuario.gender || usuario.genero || '';
    const phoneNumber = usuario.phoneNumber || usuario.telefono || '';
    const district = usuario.district || usuario.distrito || '';
    const neighborhood = usuario.neighborhood || usuario.urbanizacion || '';

    return {
        ...usuarioPublico,
        id: uid,
        uid: uid,
        nombreCompleto: fullName,
        fullName: fullName,
        correo: email,
        email: email,
        dni: dni,
        genero: gender,
        gender: gender,
        telefono: phoneNumber,
        phoneNumber: phoneNumber,
        distrito: district,
        district: district,
        urbanizacion: neighborhood,
        neighborhood: neighborhood,
        fotoPerfil: usuario.fotoPerfil || usuario.profilePhotoUrl || '',
        profilePhotoUrl: usuario.fotoPerfil || usuario.profilePhotoUrl || '',
        contactosAuxilio: Array.isArray(usuario.contactosAuxilio) ? usuario.contactosAuxilio : []
    };
}

/**
 * POST /api/v1/auth/register
 */
async function registrar(req, res) {
    try {
        const body = req.body || {};
        const dni = body.dni;
        const nombreCompleto = body.fullName || body.nombreCompleto;
        const genero = body.gender || body.genero;
        const correo = body.email || body.correo;
        const telefono = body.phoneNumber || body.telefono;
        const contrasena = body.password || body.contrasena;
        const distrito = body.district || body.distrito;
        const urbanizacion = body.neighborhood || body.urbanizacion;

        if (!correo || !contrasena || !nombreCompleto || !dni) {
            return res.status(400).json({
                status: "error",
                message: "Todos los campos obligatorios (DNI, nombre, correo y contraseña) deben completarse"
            });
        }

        const valTelefono = validarTelefonoPeru(telefono);
        if (!valTelefono.valido) {
            return res.status(400).json({
                status: "error",
                message: valTelefono.mensaje
            });
        }

        // Solo se crea la cuenta si el correo se verificó con el código enviado (ventana de 10 min)
        if (!otpStore.estaVerificado(claveRegistro(correo))) {
            return res.status(403).json({
                status: "error",
                message: "Debes verificar tu correo con el código enviado antes de crear la cuenta"
            });
        }

        const correoExistente = await usuariosStore.obtenerPorCorreoAsync(correo);
        if (correoExistente) {
            return res.status(409).json({
                status: "error",
                message: "Este correo electrónico ya está registrado en Lima en Acción"
            });
        }

        const dniExistente = await usuariosStore.obtenerPorDniAsync(dni);
        if (dniExistente) {
            return res.status(409).json({
                status: "error",
                message: "Este DNI ya se encuentra vinculado a otra cuenta"
            });
        }

        // Hashing de contraseña con Bcrypt (seguridad de nivel producción)
        const passwordHash = await bcrypt.hash(String(contrasena), 10);
        const uid = (body.id || body.uid || `usr_${Date.now()}`).trim();

        const nuevoUsuario = {
            id: uid,
            uid: uid,
            dni: String(dni).trim(),
            nombreCompleto: String(nombreCompleto).trim(),
            fullName: String(nombreCompleto).trim(),
            genero: genero ? String(genero).trim() : "No especificado",
            gender: genero ? String(genero).trim() : "No especificado",
            correo: String(correo).trim().toLowerCase(),
            email: String(correo).trim().toLowerCase(),
            telefono: valTelefono.telefono,
            phoneNumber: valTelefono.telefono,
            passwordHash: passwordHash,
            distrito: distrito ? String(distrito).trim() : "San Juan de Lurigancho",
            district: distrito ? String(distrito).trim() : "San Juan de Lurigancho",
            urbanizacion: urbanizacion ? String(urbanizacion).trim() : "",
            neighborhood: urbanizacion ? String(urbanizacion).trim() : "",
            creadoEn: new Date().toISOString(),
            createdAt: Date.now()
        };

        const guardado = await usuariosStore.guardarNuevo(nuevoUsuario);
        otpStore.consumirOtp(claveRegistro(correo)); // la verificación sirve para una sola cuenta
        console.log(`[BACKEND AUTH] Nuevo vecino registrado con Bcrypt: ${guardado.correo} (${guardado.nombreCompleto} - DNI ${guardado.dni})`);

        return res.status(201).json({
            status: "success",
            message: "Usuario registrado exitosamente en el servidor",
            data: sanitizarUsuario(guardado)
        });
    } catch (error) {
        console.error('[BACKEND AUTH] Error en registro:', error);
        return res.status(500).json({
            status: "error",
            message: "Error interno del servidor al registrar usuario: " + error.message
        });
    }
}

/**
 * POST /api/v1/auth/login
 */
async function login(req, res) {
    try {
        const body = req.body || {};
        const correo = body.email || body.correo;
        const contrasena = body.password || body.contrasena;

        if (!correo || !contrasena) {
            return res.status(400).json({
                status: "error",
                message: "Debes enviar tu correo y contraseña"
            });
        }

        let usuario = await usuariosStore.obtenerPorCorreoAsync(correo);
        if (!usuario) {
            console.log(`[BACKEND AUTH] ⚠️ Intento de login fallido (correo no registrado): ${correo}`);
            return res.status(401).json({
                status: "error",
                message: "Credenciales inválidas"
            });
        }

        // Verificación prioritaria con Bcrypt hash; si la cuenta es legacy sin passwordHash,
        // valida texto plano una última vez y la migra automáticamente a Bcrypt.
        let passwordValida = false;
        let requiereMigracionHash = false;
        if (usuario.passwordHash) {
            try {
                passwordValida = await bcrypt.compare(String(contrasena), usuario.passwordHash);
            } catch (e) {
                console.error("[BACKEND AUTH] Error al comparar Bcrypt:", e.message);
            }
        }

        if (!passwordValida && !usuario.passwordHash && (usuario.contrasena || usuario.password)) {
            passwordValida = (usuario.contrasena === String(contrasena) || usuario.password === String(contrasena));
            if (passwordValida) {
                requiereMigracionHash = true;
            }
        }

        if (!passwordValida) {
            console.log(`[BACKEND AUTH] ⚠️ Intento de login fallido (contraseña no válida): ${correo}`);
            return res.status(401).json({
                status: "error",
                message: "Credenciales inválidas"
            });
        }

        if (requiereMigracionHash) {
            try {
                const nuevoHash = await bcrypt.hash(String(contrasena), 10);
                await usuariosStore.actualizarUsuario(usuario.correo || correo, {
                    passwordHash: nuevoHash,
                    limpiarContrasenaPlana: true
                });
            } catch (migErr) {
                console.warn("[BACKEND AUTH] No se pudo migrar contraseña legacy a Bcrypt:", migErr.message);
            }
        }

        console.log(`[BACKEND AUTH] Inicio de sesión exitoso: ${usuario.correo || usuario.email} (${usuario.nombreCompleto || usuario.fullName})`);

        return res.status(200).json({
            status: "success",
            message: "Inicio de sesión correcto",
            data: sanitizarUsuario(usuario)
        });
    } catch (error) {
        console.error('[BACKEND AUTH] Error en login:', error);
        return res.status(500).json({
            status: "error",
            message: "Error interno del servidor al iniciar sesión: " + error.message
        });
    }
}

/**
 * GET /api/v1/auth/usuarios
 */
async function listarUsuarios(req, res) {
    try {
        const rawUsuarios = await usuariosStore.obtenerTodosAsync();
        const usuarios = rawUsuarios.map(sanitizarUsuario);
        return res.status(200).json({
            status: "success",
            total: usuarios.length,
            data: usuarios
        });
    } catch (error) {
        return res.status(500).json({
            status: "error",
            message: "Error al listar usuarios: " + error.message
        });
    }
}

/**
 * POST /api/v1/auth/update
 */
async function actualizar(req, res) {
    try {
        const body = req.body || {};
        const correo = (body.email || body.correo || '').trim().toLowerCase();
        const dni = String(body.dni || '').trim();

        if (!correo && !dni) {
            return res.status(400).json({ status: "error", message: "Correo o DNI es requerido" });
        }

        const datos = {};
        const nombre = (body.fullName || body.nombreCompleto || '').trim();
        if (nombre) {
            datos.nombreCompleto = nombre;
            datos.fullName = nombre;
        }
        const fono = (body.phoneNumber || body.telefono || '').trim();
        if (fono) {
            const valFono = validarTelefonoPeru(fono);
            if (!valFono.valido) {
                return res.status(400).json({ status: "error", message: valFono.mensaje });
            }
            datos.telefono = valFono.telefono;
            datos.phoneNumber = valFono.telefono;
        }
        const gen = (body.gender || body.genero || '').trim();
        if (gen) {
            datos.genero = gen;
            datos.gender = gen;
        }
        const dist = (body.district || body.distrito || '').trim();
        if (dist) {
            datos.distrito = dist;
            datos.district = dist;
        }
        const urb = (body.neighborhood || body.urbanizacion || '').trim();
        if (urb) {
            datos.urbanizacion = urb;
            datos.neighborhood = urb;
        }

        const foto = body.fotoPerfil !== undefined ? body.fotoPerfil : body.profilePhotoUrl;
        if (foto !== undefined) {
            datos.fotoPerfil = String(foto);
            datos.profilePhotoUrl = String(foto);
        }

        if (body.contactosAuxilio !== undefined && Array.isArray(body.contactosAuxilio)) {
            let ownPhone = datos.telefono || '';
            if (!ownPhone) {
                const usuarioActual = correo
                    ? await usuariosStore.obtenerPorCorreoAsync?.(correo)
                    : await usuariosStore.obtenerPorDniAsync?.(dni);
                ownPhone = usuarioActual?.telefono || usuarioActual?.phoneNumber || '';
            }
            const ownPhoneNorm = ownPhone ? normalizarTelefonoPeru(ownPhone) : '';
            const seenPhones = new Set();
            const normalizedContacts = [];

            for (const c of body.contactosAuxilio) {
                if (!c || typeof c !== 'object') continue;
                const valContacto = validarTelefonoPeru(c.telefono || c.phoneNumber || '');
                if (!valContacto.valido) {
                    return res.status(400).json({ status: "error", message: valContacto.mensaje });
                }
                if (ownPhoneNorm && valContacto.telefono === ownPhoneNorm) {
                    return res.status(400).json({
                        status: "error",
                        message: "No puedes registrar tu propio número como contacto de auxilio"
                    });
                }
                if (seenPhones.has(valContacto.telefono)) {
                    return res.status(400).json({
                        status: "error",
                        message: "No puedes repetir el mismo número en dos contactos de auxilio"
                    });
                }
                seenPhones.add(valContacto.telefono);
                normalizedContacts.push({ ...c, telefono: valContacto.telefono });
            }
            datos.contactosAuxilio = normalizedContacts;
        }

        const clave = correo || dni;
        const usuarioActualizado = await usuariosStore.actualizarUsuario(clave, datos);
        if (!usuarioActualizado) {
            return res.status(404).json({ status: "error", message: "Usuario no encontrado" });
        }
        return res.status(200).json({
            status: "success",
            message: "Perfil actualizado correctamente",
            data: sanitizarUsuario(usuarioActualizado)
        });
    } catch (e) {
        return res.status(500).json({ status: "error", message: e.message });
    }
}

/**
 * DELETE /api/v1/auth/account (o POST /delete por compatibilidad)
 */
async function eliminarCuenta(req, res) {
    try {
        const body = req.body || {};
        const correo = (req.params.clave || req.query.email || body.email || body.correo || '').trim().toLowerCase();
        const dni = String(req.query.dni || body.dni || '').trim();
        const clave = correo || dni;

        if (!clave) {
            return res.status(400).json({ status: "error", message: "Correo o DNI es requerido" });
        }

        const eliminado = await usuariosStore.eliminarUsuario(clave);
        if (!eliminado) {
            return res.status(404).json({ status: "error", message: "Usuario no encontrado" });
        }

        console.log(`[BACKEND AUTH] 🗑️ Cuenta eliminada exitosamente: ${clave}`);
        return res.status(200).json({
            status: "success",
            message: "Cuenta eliminada permanentemente (Ley N° 29733)"
        });
    } catch (e) {
        return res.status(500).json({ status: "error", message: e.message });
    }
}

/**
 * POST /api/v1/auth/forgot-password
 * Valida la existencia del usuario y envía un correo con código OTP vía SMTP de Gmail.
 */
async function solicitarRecuperacion(req, res) {
    try {
        const body = req.body || {};
        const correo = (body.email || body.correo || '').trim().toLowerCase();

        if (!correo) {
            return res.status(400).json({
                status: "error",
                message: "Por favor, ingresa tu correo electrónico registrado."
            });
        }

        // 1. Verificar si el usuario existe en disco o en Firestore
        let usuario = await usuariosStore.obtenerPorCorreoAsync(correo);

        if (!usuario) {
            return res.status(404).json({
                status: "error",
                message: "No encontramos ninguna cuenta vecinal registrada con este correo electrónico."
            });
        }

        // 2. Generar código OTP criptográfico de 6 dígitos con expiración de 10 min
        const { codigo } = otpStore.guardarOtp(correo);
        const nombre = usuario.nombreCompleto || usuario.fullName || 'Vecino';

        // 3. Enviar correo real usando Nodemailer + Cuenta de Soporte
        console.log(`[SMTP] 📧 Enviando código ${codigo} a ${correo}...`);
        await emailService.enviarCodigoRecuperacion(correo, nombre, codigo);
        console.log(`[SMTP] ✅ Correo de recuperación enviado con éxito a ${correo}`);

        return res.status(200).json({
            status: "success",
            message: `Hemos enviado un código de seguridad de 6 dígitos a tu correo: ${correo}`,
            data: { correo }
        });
    } catch (error) {
        console.error('[SMTP] ❌ Error al enviar correo de recuperación:', error);
        return res.status(500).json({
            status: "error",
            message: "No se pudo enviar el correo de recuperación. Por favor intenta nuevamente en unos momentos."
        });
    }
}

/**
 * POST /api/v1/auth/verify-reset-code
 * Valida si el código de 6 dígitos es correcto y no ha vencido.
 */
async function verificarCodigoRecuperacion(req, res) {
    try {
        const body = req.body || {};
        const correo = (body.email || body.correo || '').trim().toLowerCase();
        const codigo = (body.code || body.codigo || '').trim();

        if (!correo || !codigo) {
            return res.status(400).json({
                status: "error",
                message: "Correo y código de verificación son requeridos."
            });
        }

        const validacion = otpStore.verificarOtp(correo, codigo);
        if (!validacion.valido) {
            return res.status(400).json({
                status: "error",
                message: validacion.mensaje
            });
        }

        return res.status(200).json({
            status: "success",
            message: "Código verificado exitosamente."
        });
    } catch (error) {
        return res.status(500).json({ status: "error", message: error.message });
    }
}

/**
 * POST /api/v1/auth/reset-password
 * Valida el código y actualiza la contraseña en Firestore y en local.
 */
async function restablecerContrasena(req, res) {
    try {
        const body = req.body || {};
        const correo = (body.email || body.correo || '').trim().toLowerCase();
        const codigo = (body.code || body.codigo || '').trim();
        const nuevaContrasena = (body.newPassword || body.nuevaContrasena || body.contrasena || '').trim();

        if (!correo || !codigo || !nuevaContrasena) {
            return res.status(400).json({
                status: "error",
                message: "Correo, código y nueva contraseña son obligatorios."
            });
        }

        if (nuevaContrasena.length < 6) {
            return res.status(400).json({
                status: "error",
                message: "La nueva contraseña debe tener al menos 6 caracteres."
            });
        }

        // 1. Validar código OTP
        const validacion = otpStore.verificarOtp(correo, codigo);
        if (!validacion.valido) {
            return res.status(400).json({
                status: "error",
                message: validacion.mensaje
            });
        }

        // 2. Consumir código (un solo uso)
        otpStore.consumirOtp(correo);

        // 3. Actualizar contraseña en almacenamiento local y en Firebase Cloud Firestore
        const passwordHash = await bcrypt.hash(String(nuevaContrasena), 10);
        const actualizacion = {
            passwordHash: passwordHash,
            limpiarContrasenaPlana: true
        };
        const usuarioActualizado = await usuariosStore.actualizarUsuario(correo, actualizacion);

        if (!usuarioActualizado) {
            return res.status(404).json({
                status: "error",
                message: "No se pudo actualizar la contraseña. Usuario no encontrado."
            });
        }

        console.log(`[BACKEND AUTH] 🔑 Contraseña restablecida con éxito para: ${correo}`);
        return res.status(200).json({
            status: "success",
            message: "Tu contraseña ha sido restablecida con éxito. Ya puedes iniciar sesión con tu nueva clave."
        });
    } catch (error) {
        console.error('[BACKEND AUTH] ❌ Error al restablecer contraseña:', error);
        return res.status(500).json({ status: "error", message: error.message });
    }
}


/**
 * POST /api/v1/auth/send-register-code
 * Valida unicidad y envia codigo OTP de 6 digitos (valido por 1 min) por Gmail
 */
async function solicitarCodigoRegistro(req, res) {
    try {
        const body = req.body || {};
        const correo = (body.email || body.correo || '').trim().toLowerCase();
        const dni = String(body.dni || '').trim();
        const nombre = (body.fullName || body.nombreCompleto || 'Vecino').trim();
        const telefono = (body.phoneNumber || body.telefono || '').trim();

        if (!correo || !dni) {
            return res.status(400).json({
                status: 'error',
                message: 'Correo electronico y DNI son obligatorios.'
            });
        }

        let telefonoNormalizado = '';
        if (telefono) {
            const valTel = validarTelefonoPeru(telefono);
            if (!valTel.valido) {
                return res.status(400).json({
                    status: 'error',
                    message: valTel.mensaje
                });
            }
            telefonoNormalizado = valTel.telefono;
        }

        let usuarioExistente = await usuariosStore.obtenerPorCorreoAsync(correo);
        if (usuarioExistente) {
            return res.status(409).json({
                status: 'error',
                message: 'Este correo electronico ya esta registrado en Lima en Accion'
            });
        }

        let dniExistente = await usuariosStore.obtenerPorDniAsync(dni);
        if (dniExistente) {
            return res.status(409).json({
                status: 'error',
                message: 'Este DNI ya se encuentra vinculado a otra cuenta'
            });
        }

        // Clave propia del flujo de registro (no choca con la recuperación de contraseña, que usa el correo solo).
        // 5 minutos: un correo de Gmail puede tardar más de 1 minuto en llegar.
        const { codigo } = otpStore.guardarOtp(claveRegistro(correo), 5 * 60 * 1000);
        console.log('[REGISTRO OTP] Generado codigo para ' + correo);

        try {
            await emailService.enviarCodigoVerificacionRegistro(correo, nombre, codigo);
            console.log('[REGISTRO OTP] Correo enviado exitosamente a ' + correo);
        } catch (mailError) {
            console.error('[REGISTRO OTP] Error al enviar correo:', mailError.message);
            otpStore.consumirOtp(claveRegistro(correo));
            return res.status(502).json({
                status: 'error',
                message: 'No se pudo enviar el correo de verificacion. Revisa la direccion e intentalo de nuevo.'
            });
        }

        // El código NUNCA viaja en la respuesta: solo llega al correo del usuario.
        return res.status(200).json({
            status: 'success',
            message: 'Codigo de verificacion de 6 digitos enviado a ' + correo,
            data: {
                correo: correo,
                telefono: telefonoNormalizado || telefono
            }
        });
    } catch (e) {
        console.error('[REGISTRO OTP] Error:', e);
        return res.status(500).json({
            status: 'error',
            message: 'Error al generar codigo de verificacion: ' + e.message
        });
    }
}

/**
 * POST /api/v1/auth/verify-register-code
 */
async function verificarCodigoRegistro(req, res) {
    try {
        const body = req.body || {};
        const correo = (body.email || body.correo || '').trim().toLowerCase();
        const codigo = (body.code || body.codigo || '').trim();

        if (!correo || !codigo) {
            return res.status(400).json({
                status: 'error',
                message: 'Correo y codigo son requeridos.'
            });
        }

        const validacion = otpStore.verificarOtp(claveRegistro(correo), codigo);
        if (!validacion.valido) {
            return res.status(400).json({
                status: 'error',
                message: validacion.mensaje
            });
        }

        // Habilita POST /register para este correo durante 10 minutos
        otpStore.marcarVerificado(claveRegistro(correo));

        return res.status(200).json({
            status: 'success',
            message: 'Codigo verificado exitosamente.'
        });
    } catch (e) {
        return res.status(500).json({
            status: 'error',
            message: e.message
        });
    }
}

module.exports = {
    solicitarCodigoRegistro,
    verificarCodigoRegistro,
    registrar,
    registrarUsuario: registrar,
    login,
    iniciarSesion: login,
    listarUsuarios,
    actualizar,
    actualizarPerfil: actualizar,
    eliminarCuenta,
    solicitarRecuperacion,
    verificarCodigoRecuperacion,
    restablecerContrasena
};
