package com.nigma.gymwise.GymWise.infrastructure.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import static com.nigma.gymwise.GymWise.infrastructure.jwt.Constants.*;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

import com.nigma.gymwise.GymWise.infrastructure.service.CustomUserDetailService;

public class JWTValidate {

    public static boolean tokenExists(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse) {

        String header = httpServletRequest.getHeader(HEADER_AUTHORIZATION);

        return header != null && header.startsWith(TOKEN_BEARER_PREFIX);

    }

    public static Claims JWTValid(HttpServletRequest httpServletRequest, String secretKey) {

        String jwtToken = httpServletRequest.getHeader(HEADER_AUTHORIZATION).replace(TOKEN_BEARER_PREFIX, "");

        return Jwts.parser()
                .verifyWith(getSignedKey(secretKey))
                .build()
                .parseSignedClaims(jwtToken)
                .getPayload();

    }

    public static void setAuthentication(Claims claims, CustomUserDetailService customUserDetailService) {
        UserDetails userDetails = customUserDetailService.loadUserByUsername(claims.getSubject());
        UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(userDetails,
                null, userDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authenticationToken);
    }

}
