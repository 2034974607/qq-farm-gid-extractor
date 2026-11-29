package app.offline.friendhar;

/** Small deterministic display policy for credential previews; never returns a code fragment. */
public final class SecurityDisplay {
    private static final String MASK = "••••••••";

    private SecurityDisplay() { }

    public static String maskedCode(String code) {
        if (code == null || code.isEmpty()) return "";
        return MASK;
    }

    /** Retain only a digest while waiting; clipboard replacements must match both marker and content. */
    public static byte[] fingerprint(CharSequence text) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                digest.update((byte) (c >>> 8));
                digest.update((byte) c);
            }
            return digest.digest();
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable");
        }
    }

    public static boolean ownsClipboard(String marker, byte[] expected, CharSequence label, CharSequence text) {
        return marker != null && expected != null && label != null && text != null && text.length() <= 8192
                && marker.contentEquals(label)
                && java.security.MessageDigest.isEqual(expected, fingerprint(text));
    }
}
