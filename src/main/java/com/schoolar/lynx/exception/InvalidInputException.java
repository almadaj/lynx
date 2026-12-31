package com.schoolar.lynx.exception;

/**
 * Entrada inválida enviada pelo usuário (ex.: arquivo de upload fora do formato).
 * A mensagem é exibida ao usuário, então deve ser escrita para ele e não expor detalhes internos.
 */
public class InvalidInputException extends RuntimeException {

    public InvalidInputException(String message) {
        super(message);
    }

    public InvalidInputException(String message, Throwable cause) {
        super(message, cause);
    }
}
