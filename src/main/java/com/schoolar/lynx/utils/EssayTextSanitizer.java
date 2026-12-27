package com.schoolar.lynx.utils;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Normaliza textos livres da redação antes de irem para a IA.
 * O texto sanitizado é o mesmo que é gravado e usado para calcular as posições dos erros.
 */
public final class EssayTextSanitizer {

    // Caracteres invisíveis e de controle de direção, usados para esconder instruções no texto.
    private static final Pattern INVISIBLE = Pattern.compile(
            "[\\u00AD\\u180E\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u2064\\u2066-\\u206F\\uFEFF\\uFFF9-\\uFFFB]"
    );

    // Controles C0/C1, exceto tabulação e quebra de linha.
    private static final Pattern CONTROL = Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F-\\x9F]");

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]");

    private EssayTextSanitizer() {
    }

    public static String sanitize(String text) {
        if (text == null) {
            return "";
        }

        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC)
                .replace("\r\n", "\n")
                .replace('\r', '\n');

        normalized = INVISIBLE.matcher(normalized).replaceAll("");
        normalized = CONTROL.matcher(normalized).replaceAll("");

        return normalized.strip();
    }

    /**
     * Conta como palavra cada trecho separado por espaço que tenha ao menos uma letra ou número.
     */
    public static int countWords(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }

        int count = 0;
        for (String token : text.strip().split("\\s+")) {
            if (WORD.matcher(token).find()) {
                count++;
            }
        }
        return count;
    }
}
