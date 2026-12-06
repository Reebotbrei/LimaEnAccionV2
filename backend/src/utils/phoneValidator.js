const EMERGENCY_NUMBERS = new Set(['105', '106', '115', '116', '119', '911']);

function normalizarTelefonoPeru(raw) {
    const digits = String(raw || '').replace(/\D/g, '');
    if (digits.length === 11 && digits.startsWith('519')) {
        return digits.slice(2);
    }
    return digits;
}

function validarTelefonoPeru(raw) {
    const digits = normalizarTelefonoPeru(raw);

    if (!digits) {
        return { valido: false, telefono: digits, mensaje: 'Ingresa un número de celular' };
    }
    if (EMERGENCY_NUMBERS.has(digits)) {
        return {
            valido: false,
            telefono: digits,
            mensaje: 'No ingreses líneas de emergencia; usa un celular personal'
        };
    }
    if (!digits.startsWith('9')) {
        return { valido: false, telefono: digits, mensaje: 'El celular peruano debe iniciar con 9' };
    }
    if (digits.length !== 9) {
        return { valido: false, telefono: digits, mensaje: 'El celular debe tener 9 dígitos' };
    }

    const tail = digits.slice(1);
    if (new Set(tail).size === 1) {
        return {
            valido: false,
            telefono: digits,
            mensaje: 'Ingresa un número de celular real (no dígitos repetidos)'
        };
    }

    const diffs = new Set();
    for (let i = 1; i < tail.length; i++) {
        diffs.add(Number(tail[i]) - Number(tail[i - 1]));
    }
    if (diffs.size === 1 && (diffs.has(1) || diffs.has(-1))) {
        return {
            valido: false,
            telefono: digits,
            mensaje: 'Ingresa un número de celular real (no secuencias consecutivas)'
        };
    }

    let altFull = digits[0] === digits[2];
    if (altFull) {
        for (let i = 0; i < digits.length; i++) {
            if (digits[i] !== digits[i % 2]) {
                altFull = false;
                break;
            }
        }
    }
    const pairs = new Set();
    for (let i = 0; i < tail.length; i += 2) {
        pairs.add(tail.slice(i, i + 2));
    }
    const altTail = pairs.size === 1;

    if (altFull || altTail) {
        return {
            valido: false,
            telefono: digits,
            mensaje: 'Ingresa un número de celular real (patrón no válido)'
        };
    }

    return { valido: true, telefono: digits, mensaje: null };
}

module.exports = {
    normalizarTelefonoPeru,
    validarTelefonoPeru
};
