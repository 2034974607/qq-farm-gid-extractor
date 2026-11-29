import java.net.SocketPermission;
import java.security.Permission;

/** Run the actual parser and sample suite while the JVM denies every socket. */
@SuppressWarnings("removal")
public final class OfflineTest {
    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) {
                if (permission instanceof SocketPermission) {
                    throw new SecurityException("Network is disabled for offline acceptance");
                }
            }
            @Override public void checkPermission(Permission permission, Object context) {
                checkPermission(permission);
            }
        });
        CoreTest.main(args);
        PolicyTest.main(new String[0]);
        ImportFingerprintTest.main(new String[0]);
        ImportStatusTest.main(new String[0]);
        System.out.println("OFFLINE PASS: all parser tests ran with SocketPermission denied.");
    }
}
