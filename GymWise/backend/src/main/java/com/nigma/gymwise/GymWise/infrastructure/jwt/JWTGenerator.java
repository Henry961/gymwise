package com.nigma.gymwise.GymWise.infrastructure.jwt;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class JWTGenerator {

    private final String jwtSecretKey;

    public JWTGenerator(@Value("${jwt.secret-key:}") String jwtSecretKey) {
        this.jwtSecretKey = jwtSecretKey;
    }

    public String getToken(String username, String name, String urlImg) {
        return getToken(username, name, urlImg, null);
    }

    public String getToken(String username, String name, String urlImg, Integer userId) {

        String authorityString = SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .findFirst()
                .map(GrantedAuthority::getAuthority)
                .orElse("");
        List<GrantedAuthority> authorityList = AuthorityUtils.commaSeparatedStringToAuthorityList(authorityString);

        JwtBuilder builder = Jwts.builder()
                .setId("enigma")
                .setSubject(username)
                .claim("authorities",
                        authorityList.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toList()))
                .claim("name", name)
                .claim("urlImg", urlImg);

        if (userId != null) {
            builder.claim("userId", userId);
        }

        String token = builder
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + Constants.TOKEN_EXPIRATION_TIME))
                .signWith(Constants.getSignedKey(jwtSecretKey), SignatureAlgorithm.HS512).compact();

        return "Bearer " + token;
    }

}
