package com.castortech.mdbxjni;

/** Derives the keys of a secondary database from the records of its primary database. */
public interface SecondaryKeyCreator {
    /**
     * Creates the secondary key for a primary record.
     *
     * @param secondary the secondary database the key is for
     * @param key the primary key
     * @param data the primary value
     * @return the secondary key
     */
    byte[] createSecondaryKey(SecondaryDatabase secondary, byte[] key, byte[] data);
}