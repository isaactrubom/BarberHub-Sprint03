package com.barberhub.api.seguridad;

import com.barberhub.api.config.BarberHubProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;

/** Emite y valida los JWT (HS256). Payload: sub (id), rol, barberiaId. */
@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final BarberHubProperties props;
    private final Clock reloj;

    public TokenService(BarberHubProperties props, Clock reloj) {
        if (props.jwtSecreto() == null || props.jwtSecreto().length() < 32) {
            throw new IllegalStateException(
                    "Falta la clave JWT: define BH_JWT_SECRET (mínimo 32 caracteres) o usa el perfil dev");
        }
        SecretKey clave = new SecretKeySpec(props.jwtSecreto().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(clave));
        this.decoder = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
        this.props = props;
        this.reloj = reloj;
    }

    public String emitir(int idUsuario, String rol, Integer barberiaId) {
        // El token caduca según la hora real, aunque el reloj de negocio esté fijado para una demo
        Instant ahora = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("barberhub-api")
                .subject(String.valueOf(idUsuario))
                .issuedAt(ahora)
                .expiresAt(ahora.plus(props.jwtDuracion()))
                .claim("rol", rol);
        if (barberiaId != null) {
            claims.claim("barberiaId", barberiaId);
        }
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return encoder.encode(JwtEncoderParameters.from(cabecera, claims.build())).getTokenValue();
    }

    public long segundosValidez() {
        return props.jwtDuracion().toSeconds();
    }

    public JwtDecoder decoder() {
        return decoder;
    }
}
