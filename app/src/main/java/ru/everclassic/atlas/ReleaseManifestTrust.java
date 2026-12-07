package ru.everclassic.atlas;

import android.content.Context;
import java.io.*;
import java.security.GeneralSecurityException;


final class ReleaseManifestTrust {
    private static final String KEY_ASSET="update_trust/manifest_p256.spki";
    static SignedManifest authenticate(Context context,InputStream manifest,InputStream signature)throws IOException,GeneralSecurityException {

        try(InputStream trusted=context.getAssets().open(KEY_ASSET)){
            return SignedManifest.verify(manifest,signature,trusted);
        }
    }
    private ReleaseManifestTrust(){}
}
