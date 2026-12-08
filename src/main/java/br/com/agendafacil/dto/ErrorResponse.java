package br.com.agendafacil.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Formato padrão de erro da API. Nunca expõe stack trace ou detalhes internos.
 */
public record ErrorResponse(LocalDateTime timestamp, int status, String erro, String mensagem, List<String> detalhes) {
}
