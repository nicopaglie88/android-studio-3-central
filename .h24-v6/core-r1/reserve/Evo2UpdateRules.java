package it.evoluzione.app;

import java.net.URI;
import java.util.Set;

final class Evo2UpdateRules {
    static final String HOST = "evoluzione-pwa.vercel.app";
    static final long LIMIT = 130L * 1024 * 1024;
    private Evo2UpdateRules() {}
    static boolean trusted(URI uri) {
        return "https".equals(uri.getScheme()) && HOST.equals(uri.getHost())
                && (uri.getPort() == -1 || uri.getPort() == 443)
                && uri.getRawUserInfo() == null && uri.getRawQuery() == null && uri.getRawFragment() == null;
    }
    static boolean release(URI uri, String version, long code, String sha, long size) {
        return trusted(uri) && uri.getRawPath() != null
                && uri.getRawPath().matches("/evo2/releases/[A-Za-z0-9][A-Za-z0-9._-]{0,117}\\.apk")
                && version.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")
                && code > 0 && code <= Integer.MAX_VALUE && sha.matches("[a-fA-F0-9]{64}")
                && (size == -1 || (size > 0 && size <= LIMIT));
    }
    static boolean install(String installedPackage, long installedCode, Set<String> oldCerts, String archivePackage,
                           String expectedVersion, String archiveVersion, long expectedCode, long archiveCode, Set<String> newCerts) {
        return installedPackage.equals(archivePackage) && expectedVersion.equals(archiveVersion)
                && expectedCode == archiveCode && archiveCode > installedCode && !oldCerts.isEmpty() && oldCerts.equals(newCerts);
    }
}
