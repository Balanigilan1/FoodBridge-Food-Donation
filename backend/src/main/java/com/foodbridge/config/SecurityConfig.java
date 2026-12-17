
package com.foodbridge.config;
import com.foodbridge.security.*;  
import org.springframework.beans.factory.annotation.Value; 
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity; 
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder; 
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain; 
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*; 
import java.util.*;
@Configuration 
@EnableMethodSecurity
public class SecurityConfig {
	
 @Value("${app.cors-origins}") 
 private String origins;
 
 @Bean PasswordEncoder passwordEncoder(){
	 return new BCryptPasswordEncoder();
	 } 
 @Bean SecurityFilterChain chain(HttpSecurity http,JwtAuthFilter jwt)throws Exception{
  return http.csrf(c->c.disable()).cors(c->c.configurationSource(cors()))
   .sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .authorizeHttpRequests(a->a.requestMatchers("/api/auth/**","/error").permitAll().anyRequest().authenticated())
   .addFilterBefore(jwt,UsernamePasswordAuthenticationFilter.class).build();
 }
 @Bean CorsConfigurationSource cors(){
	 CorsConfiguration c=new CorsConfiguration();
	 c.setAllowedOrigins(Arrays.asList(origins.split(",")));
	 c.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));
	 c.setAllowedHeaders(List.of("Authorization","Content-Type"));
	 c.setAllowCredentials(false);
	 UrlBasedCorsConfigurationSource s=new UrlBasedCorsConfigurationSource();
	 s.registerCorsConfiguration("/**",c);
	 return s;
	 }
}
