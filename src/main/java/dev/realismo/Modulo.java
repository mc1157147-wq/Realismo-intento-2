package dev.realismo;

/** Cada mecanica del plugin es un modulo que se activa y desactiva. */
public interface Modulo {
    void activar();

    void desactivar();
}
