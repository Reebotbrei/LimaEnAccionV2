const nodemailer = require('nodemailer');

// Credenciales SMTP: se leen SOLO de variables de entorno (en Azure: App Service > Configuración > Variables de entorno;
// en local: exportarlas antes de npm start). SMTP_PASS debe ser una 'contraseña de aplicación' de Google, no la clave normal.
const EMAIL_USER = process.env.SMTP_EMAIL || 'soportelimaenaccion@gmail.com';
const EMAIL_PASS = process.env.SMTP_PASS || '';
if (!EMAIL_PASS) {
    console.warn('[SMTP] ⚠️ Falta la variable SMTP_PASS: no se podrán enviar correos de verificación.');
}

const transporter = nodemailer.createTransport({
    service: 'gmail',
    auth: {
        user: EMAIL_USER,
        pass: EMAIL_PASS
    }
});

/**
 * Envía el código OTP de verificación para crear cuenta ciudadana con validez de 5 minutos.
 */
async function enviarCodigoVerificacionRegistro(destinatario, nombre, codigo) {
    const htmlContent = `
    <!DOCTYPE html>
    <html lang="es">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Código de Activación - Lima en Acción</title>
        <style>
            body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; background-color: #f3f4f6; margin: 0; padding: 20px; color: #1f2937; }
            .container { max-width: 520px; margin: 0 auto; background-color: #ffffff; border-radius: 16px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.1), 0 2px 4px -1px rgba(0, 0, 0, 0.06); }
            .header { background: linear-gradient(135deg, #15803d 0%, #166534 100%); padding: 32px 24px; text-align: center; color: #ffffff; }
            .header h1 { margin: 0; font-size: 24px; font-weight: 800; letter-spacing: 0.5px; }
            .header p { margin: 6px 0 0; font-size: 14px; opacity: 0.9; }
            .content { padding: 32px 24px; }
            .saludo { font-size: 16px; margin-bottom: 16px; }
            .info { font-size: 14px; line-height: 1.6; color: #4b5563; margin-bottom: 24px; }
            .code-box { background-color: #f0fdf4; border: 2px dashed #22c55e; border-radius: 12px; padding: 20px; text-align: center; margin-bottom: 24px; }
            .code-box .code { font-size: 38px; font-weight: 800; letter-spacing: 8px; color: #15803d; font-family: monospace; }
            .code-box .expiry { font-size: 13px; color: #166534; margin-top: 8px; font-weight: 600; }
            .warning { background-color: #eff6ff; border-left: 4px solid #3b82f6; padding: 12px 16px; border-radius: 6px; font-size: 13px; color: #1e40af; margin-bottom: 24px; line-height: 1.5; }
            .footer { background-color: #f9fafb; padding: 20px 24px; text-align: center; font-size: 12px; color: #9ca3af; border-top: 1px solid #e5e7eb; }
        </style>
    </head>
    <body>
        <div class="container">
            <div class="header">
                <h1>🛡️ Lima en Acción</h1>
                <p>Verificación de Nueva Cuenta Ciudadana</p>
            </div>
            <div class="content">
                <div class="saludo">Hola <strong>${nombre || 'Vecino'}</strong>,</div>
                <div class="info">
                    Gracias por unirte a la red de seguridad de <strong>Lima en Acción</strong>. Para confirmar la veracidad de tus datos y completar tu registro vecinal, ingresa el siguiente código de 6 dígitos en la aplicación:
                </div>
                <div class="code-box">
                    <div class="code">${codigo}</div>
                    <div class="expiry">⏱️ Válido durante 5 minutos (un solo uso)</div>
                </div>
                <div class="warning">
                    ℹ️ <strong>Importante:</strong> Pasados los 5 minutos, deberás pulsar "Reenviar código" para generar uno nuevo por motivos de seguridad.
                </div>
            </div>
            <div class="footer">
                Este es un mensaje automático de seguridad vecinal enviado por Lima en Acción.<br>
                Lima - Perú
            </div>
        </div>
    </body>
    </html>
    `;

    const mailOptions = {
        from: `"Lima en Acción · Registro" <${EMAIL_USER}>`,
        to: destinatario,
        subject: `🔐 ${codigo} es tu código de activación - Lima en Acción`,
        text: `Hola ${nombre || 'Vecino'},\n\nTu código de verificación para Lima en Acción es: ${codigo}\n\nVálido durante 5 minutos.`,
        html: htmlContent
    };

    return await transporter.sendMail(mailOptions);
}

/**
 * Envía el código OTP de recuperación de contraseña con plantilla HTML profesional.
 * Validez estándar de 10 minutos para dar tiempo a la recepción y apertura del correo.
 */
async function enviarCodigoRecuperacion(destinatario, nombre, codigo) {
    const htmlContent = `
    <!DOCTYPE html>
    <html lang="es">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Recuperación de Contraseña - Lima en Acción</title>
        <style>
            body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; background-color: #f3f4f6; margin: 0; padding: 20px; color: #1f2937; }
            .container { max-width: 520px; margin: 0 auto; background-color: #ffffff; border-radius: 16px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.1), 0 2px 4px -1px rgba(0, 0, 0, 0.06); }
            .header { background: linear-gradient(135deg, #15803d 0%, #166534 100%); padding: 32px 24px; text-align: center; color: #ffffff; }
            .header h1 { margin: 0; font-size: 24px; font-weight: 800; letter-spacing: 0.5px; }
            .header p { margin: 6px 0 0; font-size: 14px; opacity: 0.9; }
            .content { padding: 32px 24px; }
            .saludo { font-size: 16px; margin-bottom: 16px; }
            .info { font-size: 14px; line-height: 1.6; color: #4b5563; margin-bottom: 24px; }
            .code-box { background-color: #f0fdf4; border: 2px dashed #22c55e; border-radius: 12px; padding: 20px; text-align: center; margin-bottom: 24px; }
            .code-box .code { font-size: 36px; font-weight: 800; letter-spacing: 8px; color: #15803d; font-family: monospace; }
            .code-box .expiry { font-size: 12px; color: #166534; margin-top: 8px; font-weight: 600; }
            .warning { background-color: #fffbeb; border-left: 4px solid #f59e0b; padding: 12px 16px; border-radius: 6px; font-size: 13px; color: #92400e; margin-bottom: 24px; line-height: 1.5; }
            .footer { background-color: #f9fafb; padding: 20px 24px; text-align: center; font-size: 12px; color: #9ca3af; border-top: 1px solid #e5e7eb; }
        </style>
    </head>
    <body>
        <div class="container">
            <div class="header">
                <h1>🛡️ Lima en Acción</h1>
                <p>Seguridad y Vigilancia Vecinal Comunitaria</p>
            </div>
            <div class="content">
                <div class="saludo">Hola <strong>${nombre || 'Vecino'}</strong>,</div>
                <div class="info">
                    Recibimos una solicitud para restablecer la contraseña de acceso a tu cuenta ciudadana en la aplicación móvil de <strong>Lima en Acción</strong>.
                </div>
                <div class="code-box">
                    <div class="code">${codigo}</div>
                    <div class="expiry">⏱️ Válido por 10 minutos (un solo uso)</div>
                </div>
                <div class="warning">
                    ⚠️ <strong>Aviso de Seguridad:</strong> Si tú no solicitaste este cambio, no te preocupes; tu cuenta sigue protegida. Puedes ignorar este mensaje o reportarlo a soporte.
                </div>
            </div>
            <div class="footer">
                Este es un mensaje automático de seguridad enviado por la plataforma Lima en Acción.<br>
                Lima - Perú
            </div>
        </div>
    </body>
    </html>
    `;

    const mailOptions = {
        from: `"Lima en Acción · Soporte" <${EMAIL_USER}>`,
        to: destinatario,
        subject: `🔐 ${codigo} es tu código de recuperación - Lima en Acción`,
        text: `Hola ${nombre || 'Vecino'},\n\nTu código de recuperación para Lima en Acción es: ${codigo}\n\nVálido por 10 minutos.\n\nSi no solicitaste este código, ignora este mensaje.`,
        html: htmlContent
    };

    return await transporter.sendMail(mailOptions);
}

function escapeHtml(text) {
    return String(text || '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

/**
 * Envía una alerta SOS automática de alta prioridad por correo al contacto de auxilio.
 */
async function enviarAlertaSosContacto(
    destinatario,
    contactoNombre,
    ciudadanoNombre,
    ciudadanoTelefono,
    direccion,
    latitud,
    longitud,
    seguimientoUrl
) {
    const latNum = Number(latitud);
    const lngNum = Number(longitud);
    const hasCoords = Number.isFinite(latNum) && Number.isFinite(lngNum);
    const coordsText = hasCoords ? `${latNum.toFixed(6)}, ${lngNum.toFixed(6)}` : 'No disponible';
    // Solo se aceptan enlaces del propio backend con forma /seguimiento/<token>
    const liveUrl = /^https?:\/\/[^\s"'<>]+\/seguimiento\/[A-Za-z0-9_-]+$/.test(String(seguimientoUrl || '')) ? seguimientoUrl : null;
    const mapsUrl = hasCoords ? `https://maps.google.com/?q=${latNum},${lngNum}` : 'https://maps.google.com/';
    const horaLima = new Date().toLocaleString('es-PE', {
        timeZone: 'America/Lima',
        dateStyle: 'short',
        timeStyle: 'medium'
    });

    const safeContacto = escapeHtml(contactoNombre || 'Contacto de Auxilio');
    const safeCiudadano = escapeHtml(ciudadanoNombre || 'Un ciudadano');
    const safeTelefono = escapeHtml(ciudadanoTelefono || '');
    const safeDireccion = escapeHtml(direccion || 'Ubicación detectada por GPS');

    const htmlContent = `
    <!DOCTYPE html>
    <html lang="es">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>ALERTA SOS - Lima en Acción</title>
        <style>
            body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; background-color: #fef2f2; margin: 0; padding: 20px; color: #1f2937; }
            .container { max-width: 540px; margin: 0 auto; background-color: #ffffff; border-radius: 16px; overflow: hidden; border: 2px solid #dc2626; box-shadow: 0 10px 25px -5px rgba(185, 28, 28, 0.25); }
            .header { background: linear-gradient(135deg, #b91c1c 0%, #991b1b 100%); padding: 28px 24px; text-align: center; color: #ffffff; }
            .header h1 { margin: 0; font-size: 24px; font-weight: 800; letter-spacing: 0.5px; }
            .header p { margin: 6px 0 0; font-size: 14px; opacity: 0.95; }
            .content { padding: 28px 24px; }
            .saludo { font-size: 16px; margin-bottom: 14px; }
            .alert-box { background-color: #fef2f2; border-left: 4px solid #dc2626; padding: 14px 16px; border-radius: 8px; margin-bottom: 20px; font-size: 14px; line-height: 1.6; }
            .detail-row { margin: 6px 0; font-size: 14px; color: #374151; }
            .cta-wrap { text-align: center; margin: 24px 0; }
            .link-secundario { color: #1d4ed8 !important; font-weight: 600; font-size: 14px; }
            .live-note { font-size: 12px; color: #6b7280; margin-top: 10px; }
            .cta-btn { display: inline-block; background-color: #dc2626; color: #ffffff !important; text-decoration: none; font-weight: 700; font-size: 15px; padding: 14px 26px; border-radius: 10px; }
            .note { font-size: 13px; color: #4b5563; line-height: 1.5; background-color: #f9fafb; padding: 12px 14px; border-radius: 8px; }
            .footer { background-color: #f9fafb; padding: 16px 24px; text-align: center; font-size: 12px; color: #6b7280; border-top: 1px solid #e5e7eb; }
        </style>
    </head>
    <body>
        <div class="container">
            <div class="header">
                <h1>🚨 ALERTA SOS DE EMERGENCIA</h1>
                <p>Lima en Acción · Notificación Automática de Auxilio</p>
            </div>
            <div class="content">
                <div class="saludo">Hola <strong>${safeContacto}</strong>,</div>
                <div class="alert-box">
                    <strong>${safeCiudadano}</strong> activó el botón de pánico <strong>SOS</strong> y te registró como contacto de confianza. Necesita ayuda urgente.
                </div>
                <div class="detail-row"><strong>Ciudadano:</strong> ${safeCiudadano}</div>
                ${safeTelefono ? `<div class="detail-row"><strong>Teléfono:</strong> ${safeTelefono}</div>` : ''}
                <div class="detail-row"><strong>Ubicación / Referencia:</strong> ${safeDireccion}</div>
                <div class="detail-row"><strong>Coordenadas GPS:</strong> ${coordsText}</div>
                <div class="detail-row"><strong>Fecha y hora (Lima):</strong> ${escapeHtml(horaLima)}</div>
                <div class="cta-wrap">
                    ${liveUrl ? `<a class="cta-btn" href="${liveUrl}" target="_blank" rel="noopener noreferrer">🛰️ Ver ubicación EN VIVO</a><br><br>` : ''}
                    <a class="${liveUrl ? 'link-secundario' : 'cta-btn'}" href="${mapsUrl}" target="_blank" rel="noopener noreferrer">📍 Ubicación inicial en Google Maps</a>
                    ${liveUrl ? '<div class="live-note">La ubicación en vivo se actualiza cada ~10 segundos mientras la alerta siga activa.</div>' : ''}
                </div>
                <div class="note">
                    Intenta comunicarte de inmediato con ${safeCiudadano}${safeTelefono ? ` (${safeTelefono})` : ''}. Si no responde o confirmas peligro, llama al <strong>105 (PNP)</strong>, <strong>106 (SAMU)</strong> o <strong>116 (Bomberos)</strong>.
                </div>
            </div>
            <div class="footer">
                Alerta automática generada por la plataforma Lima en Acción.<br>
                Lima - Perú
            </div>
        </div>
    </body>
    </html>
    `;

    const mailOptions = {
        from: `"Lima en Acción · ALERTA SOS" <${EMAIL_USER}>`,
        to: destinatario,
        priority: 'high',
        subject: `🚨 ALERTA SOS: ${ciudadanoNombre || 'Un ciudadano'} necesita ayuda urgente`,
        text: `🚨 ALERTA SOS DE EMERGENCIA - Lima en Acción\n\nHola ${contactoNombre || 'Contacto de Auxilio'},\n\n${ciudadanoNombre || 'Un ciudadano'} activó el botón SOS y necesita ayuda urgente.${ciudadanoTelefono ? `\nTeléfono: ${ciudadanoTelefono}` : ''}\nUbicación: ${direccion || 'Detectada por GPS'}\nCoordenadas: ${coordsText}\nHora (Lima): ${horaLima}${liveUrl ? `\nUbicación EN VIVO: ${liveUrl}` : ''}\nGoogle Maps (ubicación inicial): ${mapsUrl}\n\nIntenta comunicarte de inmediato o llama al 105 (PNP).`,
        html: htmlContent
    };

    return await transporter.sendMail(mailOptions);
}

module.exports = {
    enviarCodigoVerificacionRegistro,
    enviarCodigoRecuperacion,
    enviarAlertaSosContacto
};
