package com.restaurantqr.common.storage;

/** Where uploaded files live. Local disk now; object storage can replace it at deployment. */
public interface StorageService {

    /** Saves the content and returns its generated name. */
    String store(byte[] content, String extension);

    void delete(String name);
}
