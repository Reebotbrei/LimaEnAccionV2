const express = require('express');
const router = express.Router();
const reportesController = require('../controllers/reportes.controller');
const seguimientoController = require('../controllers/seguimiento.controller');

router.get('/', reportesController.listarReportes);
router.post('/', reportesController.crearReporte);

// Seguimiento en vivo del SOS (requieren API key y el token del seguimiento)
router.post('/:id/ubicacion', seguimientoController.actualizarUbicacion);
router.post('/:id/finalizar', seguimientoController.finalizar);

// Verbos RESTful estándar: PUT para actualizar y DELETE para eliminar incidentes
router.put('/:id', reportesController.actualizarReporte);
router.patch('/:id', reportesController.actualizarReporte);
router.delete('/:id', reportesController.eliminarReporte);

module.exports = router;
