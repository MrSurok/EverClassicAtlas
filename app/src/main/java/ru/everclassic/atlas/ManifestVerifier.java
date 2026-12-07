package ru.everclassic.atlas;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.util.Arrays;

public final class ManifestVerifier {
    public static boolean verify(byte[] raw, byte[] sig, byte[] trustedSpki) throws GeneralSecurityException {
        if(raw.length==0 || raw.length>1048576 || sig.length<8 || sig.length>72) return false;
        PublicKey key=KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(trustedSpki));
        if(!(key instanceof ECPublicKey)) return false;
        ECParameterSpec actual=((ECPublicKey)key).getParams();
        AlgorithmParameters p=AlgorithmParameters.getInstance("EC"); p.init(new ECGenParameterSpec("secp256r1"));
        ECParameterSpec expected=p.getParameterSpec(ECParameterSpec.class);
        if(!actual.getCurve().equals(expected.getCurve()) || !actual.getGenerator().equals(expected.getGenerator()) || !actual.getOrder().equals(expected.getOrder()) || actual.getCofactor()!=expected.getCofactor()) return false;
        Signature verifier=Signature.getInstance("SHA256withECDSA"); verifier.initVerify(key); verifier.update(raw); return verifier.verify(sig);
    }
}
