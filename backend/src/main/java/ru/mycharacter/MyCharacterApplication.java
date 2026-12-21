package ru.mycharacter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.pem.PemSslStoreBundle;
import org.springframework.boot.ssl.pem.PemSslStoreDetails;

import javax.net.ssl.SSLContext;

@SpringBootApplication
public class MyCharacterApplication {
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && "--migrate".equals(args[0])) {
            DatabaseMigration.run();
            return;
        }
        // Set JSSE defaults before Spring creates its JWKS, OAuth and REST clients.
        String tls = System.getenv("TLS_DIR");
        if (tls != null) {
            var identity = PemSslStoreDetails.forCertificate("file:" + tls + "/cert.pem")
                    .withPrivateKey("file:" + tls + "/key.pem");
            var trust = PemSslStoreDetails.forCertificate("file:" + tls + "/ca.crt");
            SSLContext.setDefault(SslBundle.of(new PemSslStoreBundle(identity, trust)).createSslContext());
        }
        SpringApplication.run(MyCharacterApplication.class, args);
    }
}
