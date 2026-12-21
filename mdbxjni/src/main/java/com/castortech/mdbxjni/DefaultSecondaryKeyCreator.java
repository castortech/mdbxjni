package com.castortech.mdbxjni;

/** A key creator that uses the whole primary value as the secondary key. */
public class DefaultSecondaryKeyCreator implements SecondaryKeyCreator {
    private static final DefaultSecondaryKeyCreator instance = new DefaultSecondaryKeyCreator();
    
    private DefaultSecondaryKeyCreator() { }
    
    /** {@return the shared instance} */
    public static DefaultSecondaryKeyCreator getInstance() {
        return instance;
    }
    
    public byte[] createSecondaryKey(SecondaryDatabase secondary, byte[] key, byte[] data) {
    	byte[] result = data;
        return result;
    }
}
