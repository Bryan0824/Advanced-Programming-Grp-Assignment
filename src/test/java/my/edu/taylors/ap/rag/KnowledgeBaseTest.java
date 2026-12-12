package my.edu.taylors.ap.rag;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class KnowledgeBaseTest {

    @Test
    void fingerprintIsDeterministicAndChangesOnEdit(@TempDir Path tempDir) throws Exception {
        Path doc = tempDir.resolve("01-policy.md");
        Files.writeString(doc, "# Policy\nRule M1 requires passing the safety quiz.");

        String hash1 = KnowledgeBase.fingerprint(tempDir);
        String hash2 = KnowledgeBase.fingerprint(tempDir);
        assertFalse(hash1.isBlank());
        assertEquals(hash1, hash2, "Same folder contents must produce the same SHA-256 fingerprint");

        Files.writeString(doc, "# Policy\nRule M1 requires passing the safety quiz. Updated.");
        String hash3 = KnowledgeBase.fingerprint(tempDir);
        assertNotEquals(hash1, hash3, "Editing a markdown file must change the fingerprint");
    }
}