package hiou.hicham.customerservice.onboarding;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Contrôle de la pièce jointe : le type est lu dans le fichier lui-même, ni le nom ni le type annoncé ne comptent. */
final class IdentityDocument {
    static final int MAX_BYTES = 2 * 1024 * 1024;

    private IdentityDocument() {
    }

    static String contentType(byte[] content) {
        if (content == null || content.length == 0) throw bad("La pièce d'identité est obligatoire.");
        if (content.length > MAX_BYTES) throw bad("La pièce d'identité ne doit pas dépasser 2 Mo.");
        if (startsWith(content, 0xFF, 0xD8, 0xFF)) return "image/jpeg";
        if (startsWith(content, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return "image/png";
        if (startsWith(content, '%', 'P', 'D', 'F', '-')) return "application/pdf";
        throw bad("Format non accepté : JPEG, PNG ou PDF uniquement.");
    }

    private static boolean startsWith(byte[] content, int... signature) {
        if (content.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if ((content[i] & 0xFF) != signature[i]) return false;
        }
        return true;
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
