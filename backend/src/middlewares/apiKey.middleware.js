const bcrypt = require('bcryptjs');

// Hash bcrypt de la API Key (configurable vía variable de entorno API_KEY_HASH o API_KEY)
const API_KEY_HASH_BD = process.env.API_KEY_HASH || "$2b$10$KJBy5txsmtfuiehKpjOaZulvx/J0d23RoWZrHux./KWqYIXOMecpO";

/*
 Intercepta las peticiones y valida la API Key mediante hash bcrypt (o env API_KEY).
 Permite endpoints públicos como GET /usuarios y OPTIONS (CORS preflight).
 */
async function validarApiKey(req, res, next) {
    // Permitir preflight CORS y visualización pública de usuarios y reportes para revisión en navegador
    if (req.method === 'OPTIONS' || (req.method === 'GET' && (req.originalUrl.includes('/usuarios') || req.originalUrl.includes('/reportes') || req.originalUrl.includes('/api/test')))) {
        return next();
    }

    const apiKeyRecibida = req.headers['x-api-key'];

    if (!apiKeyRecibida) {
        return res.status(401).json({
            status: "error",
            message: "Acceso denegado: Cabecera 'x-api-key' no proporcionada"
        });
    }

    try {
        if (process.env.API_KEY && apiKeyRecibida === process.env.API_KEY) {
            return next();
        }

        const esValida = await bcrypt.compare(apiKeyRecibida, API_KEY_HASH_BD);
        if (!esValida) {
            return res.status(403).json({
                status: "error",
                message: "Acceso denegado: API Key inválida"
            });
        }

        next();
    } catch (error) {
        return res.status(500).json({
            status: "error",
            message: "Error interno al validar la API Key"
        });
    }
}

module.exports = {
    validarApiKey
};
