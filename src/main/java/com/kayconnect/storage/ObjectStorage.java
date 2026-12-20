package com.kayconnect.storage;

/**
 * Port de stockage objet. Les objets sont privés : leur lecture passe par des URLs pré-signées
 * à durée limitée.
 */
public interface ObjectStorage {

    /**
     * @param contentDisposition en-tête {@code Content-Disposition} servi au téléchargement, ou {@code null}
     */
    void put(String key, byte[] content, String contentType, String contentDisposition);

    void delete(String key);

    /** Contenu complet de l'objet ; réservé aux petits fichiers (ex. photo intégrée à une vCard). */
    byte[] get(String key);

    /** URL de lecture temporaire de l'objet, valable pendant la durée configurée. */
    String presignedGetUrl(String key);
}
