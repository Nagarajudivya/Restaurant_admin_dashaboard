package com.restaurantqr.common.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** File names are always generated here, so a user-supplied name can never choose a path. */
@Slf4j
@Service
public class LocalStorageService implements StorageService {

    private final Path directory;

    public LocalStorageService(@Value("${app.storage.directory}") Path directory) throws IOException {
        this.directory = Files.createDirectories(directory.toAbsolutePath().normalize());
    }

    @Override
    public String store(byte[] content, String extension) {
        String name = UUID.randomUUID() + "." + extension;
        try {
            Files.write(directory.resolve(name), content);
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(String name) {
        try {
            Files.deleteIfExists(directory.resolve(name));
        } catch (IOException e) {
            // A leftover file is harmless; failing the user's request over it is not.
            log.warn("Could not delete stored file {}", name, e);
        }
    }
}
