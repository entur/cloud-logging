package no.entur.logging.cloud.logback.logstash.test.ai;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class AiFilesTest {

    private static boolean posix(Path directory) {
        return directory.getFileSystem().supportedFileAttributeViews().contains("posix");
    }

    @Test
    public void anExistingFileWhichCannotBeMadeOwnerOnlyIsRefused(@TempDir Path directory) throws IOException {
        assumeTrue(posix(directory));
        // for example from an earlier version, readable by others
        Path existing = Files.createFile(directory.resolve("ai.full"), PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-r--r--")));

        // the permissions cannot be changed
        IOException failed = assertThrows(IOException.class,
                () -> AiFiles.createOwnerOnly(existing, path -> true, path -> { throw new IOException("Operation not permitted"); }));
        assertThat(failed).hasMessageThat().contains("unable to make it readable by the owner only");

        // the change is accepted, but has no effect
        IOException ignored = assertThrows(IOException.class, () -> AiFiles.createOwnerOnly(existing, path -> true, path -> { }));
        assertThat(ignored).hasMessageThat().contains("rw-r--r--");
    }

    @Test
    public void somethingOtherThanAFileIsRefused(@TempDir Path directory) throws IOException {
        assumeTrue(posix(directory));
        Path existing = Files.createDirectory(directory.resolve("ai.full"));

        IOException refused = assertThrows(IOException.class, () -> AiFiles.createOwnerOnly(existing));
        assertThat(refused).hasMessageThat().contains("not a regular file");
    }
}
