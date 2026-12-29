package com.flowguard.discovery;

import com.flowguard.common.BadRequestException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Checks the name of an uploaded file and turns its bytes into text. */
@Component
public class SpecFileReader {

    private static final int MAX_FILE_NAME_LENGTH = 255;

    /** Returns the file name without any folder, for example "C:\docs\api.yaml" becomes "api.yaml". */
    public String readFileName(String originalName) {
        String name = originalName == null ? "" : originalName;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);

        String lowerCase = name.toLowerCase(Locale.ROOT);
        if (!lowerCase.endsWith(".json") && !lowerCase.endsWith(".yaml") && !lowerCase.endsWith(".yml")) {
            throw new BadRequestException("Only .json, .yaml and .yml files are allowed");
        }
        if (name.length() > MAX_FILE_NAME_LENGTH || name.chars().anyMatch(Character::isISOControl)) {
            throw new BadRequestException("The file name is not valid");
        }
        return name;
    }

    public String readText(byte[] bytes) {
        String text;
        try {
            // newDecoder() fails on invalid bytes. new String(bytes) would silently replace them.
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The file must be UTF-8 text");
        }
        // Some Windows editors put an invisible marker (BOM) at the start of the file.
        text = text.startsWith("\uFEFF") ? text.substring(1) : text;
        if (text.isBlank()) {
            throw new BadRequestException("The file is empty");
        }
        return text;
    }
}
