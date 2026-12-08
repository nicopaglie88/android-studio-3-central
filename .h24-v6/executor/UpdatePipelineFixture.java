package it.evoluzione.app;
import java.net.URI;
import java.util.Set;
public final class UpdatePipelineFixture {
    record Release(String channel, String pkg, String version, long code, String cert) {}
    static String result(Release r, boolean explicitInstall, long installed, Set<String> trusted) {
        if (!"evo2".equals(r.channel()) || !"it.evoluzione.app.evo2".equals(r.pkg())) return "not-for-app";
        if (r.code() <= installed) return "current";
        if (!Evo2UpdateRules.release(URI.create("https://" + Evo2UpdateRules.HOST + "/evo2/releases/candidate.apk"),
                r.version(), r.code(), "a".repeat(64), 100)) return "invalid-release";
        if (!Evo2UpdateRules.install(r.pkg(), installed, trusted, r.pkg(), r.version(),
                r.version(), r.code(), r.code(), Set.of(r.cert()))) return "invalid-signature";
        return explicitInstall ? "may-offer-system-confirmation" : "awaiting-user";
    }
    static void expect(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        String pkg = "it.evoluzione.app.evo2";
        var good = new Release("evo2",pkg,"0.1.3",105,"fixture-a");
        expect("awaiting-user",result(good,false,104,Set.of("fixture-a")));
        expect("may-offer-system-confirmation",result(good,true,104,Set.of("fixture-a")));
        expect("invalid-signature",result(good,true,104,Set.of("fixture-b")));
        expect("current",result(good,true,105,Set.of("fixture-a")));
        expect("not-for-app",result(new Release("stable",pkg,"0.1.3",105,"fixture-a"),true,104,Set.of("fixture-a")));
        expect("not-for-app",result(new Release("evo2","it.evoluzione.app", "0.1.3",105,"fixture-a"),true,104,Set.of("fixture-a")));
        System.out.println("PASS: 6 offline release-to-consent fixtures; no APK, network or installation.");
    }
}
