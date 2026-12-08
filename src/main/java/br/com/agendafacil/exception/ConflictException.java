package br.com.agendafacil.exception;

/** Conflito com o estado atual do recurso (HTTP 409): horário ocupado, agendamento já cancelado. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
