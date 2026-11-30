package org.telegram.friendsgram;

import android.content.Context;
import java.security.GeneralSecurityException;

// JVM-only test fixture for the Android storage boundary.
final class SharedKeyStore {
    static SharedContentCipher testCipher;

    static SharedContentCipher require(Context context) throws GeneralSecurityException {
        if (testCipher == null) {
            throw new GeneralSecurityException("Test key unavailable");
        }
        return testCipher;
    }
}
