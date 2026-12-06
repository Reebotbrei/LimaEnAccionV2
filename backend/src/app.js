const express = require('express');
const cors = require('cors');

const testRoutes = require('./routes/test.routes');
const reportesRoutes = require('./routes/reportes.routes');
const emergenciasRoutes = require('./routes/emergencias.routes');
const authRoutes = require('./routes/auth.routes');
const { validarApiKey } = require('./middlewares/apiKey.middleware');
const seguimientoController = require('./controllers/seguimiento.controller');

const app = express();
// Azure App Service está detrás de un proxy HTTPS: necesario para generar enlaces https correctos
app.set('trust proxy', true);

// Middlewares globales
app.use(cors());
app.use(express.json({ limit: '10mb' }));

// Log de peticiones entrantes para ver en vivo en la consola cuando la app consume la API
app.use((req, res, next) => {
    console.log(`📡 [API CONSUMIDA] ${new Date().toLocaleTimeString()} -> ${req.method} ${req.originalUrl}`);
    next();
});

// Rutas de la API
app.use('/api', testRoutes); // Libre para comprobar conectividad rápida
app.use('/api/v1/auth', validarApiKey, authRoutes);
app.use('/api/v1/reportes', validarApiKey, reportesRoutes);
app.use('/api/v1/emergencias', validarApiKey, emergenciasRoutes);

// Página pública de ubicación en vivo del SOS (acceso solo con el token aleatorio del enlace)
app.get('/seguimiento/:token', seguimientoController.pagina);
app.get('/seguimiento/:token/datos', seguimientoController.datos);

// Ruta base de bienvenida y salud
app.get('/', (req, res) => {
    res.json({
        app: "Lima en Acción - API Backend",
        version: "1.0.0",
        status: "online",
        endpoints: [
            "/api/test",
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/usuarios",
            "/api/v1/reportes",
            "/api/v1/emergencias/directorio"
        ]
    });
});

// Manejo de 404
app.use((req, res) => {
    res.status(404).json({
        status: "error",
        message: `Ruta no encontrada: ${req.originalUrl}`
    });
});

module.exports = app;
