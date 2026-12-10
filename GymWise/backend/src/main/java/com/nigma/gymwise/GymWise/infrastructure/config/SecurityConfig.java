package com.nigma.gymwise.GymWise.infrastructure.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.nigma.gymwise.GymWise.infrastructure.jwt.JWTAuthorizationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

        private final JWTAuthorizationFilter jwtAuthorizationFilter;

        public SecurityConfig(JWTAuthorizationFilter jwtAuthorizationFilter) {
                this.jwtAuthorizationFilter = jwtAuthorizationFilter;
        }

        @Bean
        public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration)
                        throws Exception {
                return authenticationConfiguration.getAuthenticationManager();
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource() {
                CorsConfiguration config = new CorsConfiguration();
                config.setAllowedOriginPatterns(List.of(
                        "http://localhost",
                        "https://localhost",
                        "http://localhost:*",
                        "https://localhost:*",
                        "capacitor://localhost",
                        "ionic://localhost",
                        "https://*.railway.app",
                        "https://*.up.railway.app",
                        "https://*.vercel.app",
                        "https://*.netlify.app",
                        "https://gymwise.app"
                ));
                config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
                config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Idempotency-Key", "Accept", "Origin", "X-Requested-With"));
                config.setAllowCredentials(true);
                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", config);
                return source;
        }

        @Bean
        public SecurityFilterChain filterChain(HttpSecurity httpSecurity) throws Exception {
                httpSecurity.csrf(AbstractHttpConfigurer::disable)
                                .cors(Customizer.withDefaults())
                                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(auth -> auth
                                                .requestMatchers("/api/user/save").permitAll()
                                                .requestMatchers(HttpMethod.GET, "/api/exercisemachine/findAll").permitAll()
                                                .requestMatchers(HttpMethod.GET, "/api/classes/catalog", "/api/classes/instructors").permitAll()
                                                .requestMatchers("/v3/api-docs/**").permitAll()
                                                .requestMatchers("/swagger-ui/**").permitAll()
                                                .requestMatchers("/swagger-ui.html").permitAll()
                                                .requestMatchers("/swagger-resources/**").permitAll()
                                                .requestMatchers("/webjars/**").permitAll()
                                                .requestMatchers(HttpMethod.GET, "/api/user/**").hasAnyRole("1", "2")
                                                .requestMatchers(HttpMethod.GET, "/api/typedocument/**", "/api/membershiptype/**").hasAnyRole("1", "2", "3")
                                                .requestMatchers("/api/user/**", "/api/rol/**",
                                                                "/api/membershiptype/**",
                                                                "/api/typedocument/**")
                                                .hasRole("1")
                                                .requestMatchers(HttpMethod.GET, "/api/exercise/**",
                                                                "/api/exercisemachine/**",
                                                                "/api/exercisemachinerelation/**",
                                                                "/api/machinemaintenance/**")
                                                .hasAnyRole("1", "2", "3")
                                                .requestMatchers(HttpMethod.POST, "/api/machinemaintenance/**")
                                                .hasAnyRole("1", "2", "3")
                                                .requestMatchers(HttpMethod.PUT, "/api/machinemaintenance/**")
                                                .hasAnyRole("1", "2")
                                                .requestMatchers(HttpMethod.DELETE, "/api/machinemaintenance/**")
                                                .hasRole("1")
                                                .requestMatchers("/api/exercise/**", "/api/exercisemachinerelation/**",
                                                                "/api/exercisemachine/**")
                                                .hasAnyRole("1", "2")
                                                .requestMatchers(HttpMethod.GET, "/api/dietplan/**", "/api/dietmeal/**")
                                                .hasAnyRole("1", "2", "3")
                                                .requestMatchers("/api/dietplan/**", "/api/dietmeal/**")
                                                .hasAnyRole("1", "2")
                                                .requestMatchers(HttpMethod.GET, "/api/trainingrealized/**",
                                                                "/api/trainingrecommend/**")
                                                .hasAnyRole("1", "2", "3")
                                                .requestMatchers("/api/trainingrealized/**",
                                                                "/api/trainingrecommend/**")
                                                .hasAnyRole("1", "2")
                                                .requestMatchers("/api/userbody/findAll").hasAnyRole("1", "2")
                                                .requestMatchers("/api/userpreferences/findAll").hasAnyRole("1", "2")
                                                .requestMatchers("/api/usermeasures/findAll").hasAnyRole("1", "2")
                                                .requestMatchers("/api/userbody/**").hasAnyRole("1", "2", "3")
                                                .requestMatchers("/api/userpreferences/**").hasAnyRole("1", "2", "3")
                                                .requestMatchers("/api/usermeasures/**").hasAnyRole("1", "2", "3")
                                                .requestMatchers(HttpMethod.GET, "/api/userrecord/**")
                                                .hasAnyRole("1", "2", "3")
                                                .requestMatchers("/api/userrecord/**").hasAnyRole("1", "2")
                                                .requestMatchers("/api/iarecommendation/trigger-scheduled-batch").hasAnyRole("1", "2")
                                                .requestMatchers("/api/notification/**", "/api/feedback/**",
                                                                "/api/iarecommendation/**")
                                                .hasAnyRole("1", "2", "3")
                                                .requestMatchers("/api/security/**").permitAll()
                                                .requestMatchers("/api/v1/payments/webhooks/**", "/api/v1/payments/banks", "/api/v1/payments/checkout/**").permitAll()
                                                .requestMatchers("/api/v1/payments/cash", "/api/v1/payments/all", "/api/v1/payments/dues").hasRole("1")
                                                .requestMatchers("/api/v1/payments/**").hasAnyRole("1", "2", "3")
                                                .requestMatchers(HttpMethod.GET, "/api/classes/**").hasAnyRole("1", "2", "3")
                                                .requestMatchers(HttpMethod.PUT, "/api/classes/enrollments/*/attendance").hasAnyRole("1", "2")
                                                .requestMatchers("/api/classes/schedules/*/enroll", "/api/classes/enrollments/**").hasAnyRole("1", "2", "3")
                                                .requestMatchers("/api/classes/**").hasRole("1")
                                                .requestMatchers("/api/reports/**").hasRole("1")
                                                .requestMatchers("/api/vip-sessions/**").hasAnyRole("1", "2")
                                                .requestMatchers("/api/dashboard/**").authenticated()
                                                .anyRequest().authenticated())
                                .addFilterAfter(jwtAuthorizationFilter, UsernamePasswordAuthenticationFilter.class);

                return httpSecurity.build();
        }

}
