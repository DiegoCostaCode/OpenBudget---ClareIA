package br.com.diegocosta.openbudget.auth.config;

import br.com.diegocosta.openbudget.auth.model.User;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTCreationException;
import com.auth0.jwt.exceptions.JWTVerificationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class JwtTokenProvider {

    @Value("${api.security.token.secret}")
    private String secret;

    @Value("${api.sercurity.token.issuer}")
    private String issuer;

    @Value("${api.security.token.acess-token-expiration}")
    private Long acessTokenExpiration;

    public String generateToken(User user) {

        try {
            Algorithm algorithm = Algorithm.HMAC256(secret);

            return JWT.create().withIssuer(issuer)
                    .withSubject(user.getEmail())
                    .withExpiresAt(generateExpirationDate())
                    .sign(algorithm);
        } catch (JWTCreationException e) {
            throw  new RuntimeException("Error while creating JWT token",e);
        }
    }

    public boolean validateToken(String token) {

        try {
            Algorithm algorithm =
                    Algorithm.HMAC256(secret);

            JWT.require(algorithm)
                    .withIssuer(issuer)
                    .build()
                    .verify(token);

            return true;

        } catch (JWTVerificationException e ) {
            return false;
        }
    }

    public String getUsername(String token) {

        try {
            Algorithm algorithm =
                    Algorithm.HMAC256(secret);

            return JWT.require(algorithm)
                    .withIssuer(issuer)
                    .build()
                    .verify(token)
                    .getSubject();

        } catch (JWTVerificationException e ) {
            throw new RuntimeException( "Invalid JWT token", e );
        }
    }

    private Instant generateExpirationDate(){
        return Instant.now().plus(acessTokenExpiration, ChronoUnit.SECONDS);
    }

}
