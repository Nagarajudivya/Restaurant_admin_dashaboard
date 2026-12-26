package com.restaurantqr.common.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Keeps files and database rows in step, although a database transaction cannot cover the disk. */
@Service
@RequiredArgsConstructor
public class ImageUploadService {

    private final ImageProcessor processor;
    private final StorageService storage;

    /**
     * @param saveName saves the new file name in its own transaction and returns the previous name, or null
     */
    public void replace(MultipartFile file, UnaryOperator<String> saveName) {
        ImageProcessor.Image image = processor.process(read(file));
        String newName = storage.store(image.content(), image.extension());
        String oldName;
        try {
            oldName = saveName.apply(newName);
        } catch (RuntimeException e) {
            storage.delete(newName);
            throw e;
        }
        if (oldName != null) {
            storage.delete(oldName);
        }
    }

    public void delete(String name) {
        if (name != null) {
            storage.delete(name);
        }
    }

    private static byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
