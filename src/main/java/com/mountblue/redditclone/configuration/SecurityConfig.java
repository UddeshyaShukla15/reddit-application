package com.mountblue.redditclone.configuration;

import com.mountblue.redditclone.service.CustomUserDetailsService;
import com.mountblue.redditclone.service.OAuth2UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomUserDetailsService customUserDetailsService;
    private final UserRepository userRepository;
    private final OAuth2UserService oAuth2UserService;

    public SecurityConfig(CustomUserDetailsService customUserDetailsService,
                          UserRepository userRepository, OAuth2UserService oAuth2UserService) {
        this.customUserDetailsService = customUserDetailsService;
        this.userRepository = userRepository;
        this.oAuth2UserService = oAuth2UserService;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/", "/register", "/login", "/loginUser",
                                "/css/**", "/js/**", "/images/**",
                                "/r/**",
                                "/u/**",
                                "/post/**"
                        ).permitAll()
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/loginUser")
                        .usernameParameter("emailOrUsername")
                        .passwordParameter("password")
                        .successHandler(customSuccessHandler())
                        .failureUrl("/login?error=true")
                        .permitAll()
                )
                .oauth2Login(oauth2 -> oauth2
                        .loginPage("/login")
                        .userInfoEndpoint(info -> info
                                .userService(oAuth2UserService)
                        )
                        .successHandler(oAuth2SuccessHandler())
                        .failureUrl("/login?error=true")
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                )
                .userDetailsService(customUserDetailsService);

        return http.build();
    }

    @Bean
    public AuthenticationSuccessHandler customSuccessHandler() {
        return (request, response, authentication) -> {
            String username = authentication.getName();
            User user = userRepository.findByUsername(username).orElse(null);
            if (user != null) {
                populateSession(request, user);
            }
            response.sendRedirect("/");
        };
    }


    @Bean
    public AuthenticationSuccessHandler oAuth2SuccessHandler() {
        return (request, response, authentication) -> {
            // OAuth2 principal name is the Google email
            String email = authentication.getName();
            User user = userRepository.findByEmail(email).orElse(null);
            if (user != null) {
                populateSession(request, user);
            }
            response.sendRedirect("/");
        };
    }

    private void populateSession(HttpServletRequest request, User user) {
        HttpSession session = request.getSession();
        session.setAttribute("userId",       user.getId());
        session.setAttribute("loggedInUser", user);
        session.setAttribute("username",     user.getUsername());
        session.setAttribute("userEmail",    user.getEmail());
    }
//    @Bean
//    public AuthenticationSuccessHandler customSuccessHandler() {
//        return new AuthenticationSuccessHandler() {
//            @Override
//            public void onAuthenticationSuccess(HttpServletRequest request,
//                                                HttpServletResponse response,
//                                                Authentication authentication)
//                    throws IOException {
//
//                String username = authentication.getName(); // Spring stores username here
//                User user = userRepository.findByUsername(username)
//                        .orElse(null);
//
//                if (user != null) {
//                    HttpSession session = request.getSession();
//                    session.setAttribute("userId",       user.getId());
//                    session.setAttribute("loggedInUser", user);
//                    session.setAttribute("username",     user.getUsername());
//                    session.setAttribute("userEmail",    user.getEmail());
//                }
//
//                response.sendRedirect("/");
//            }
//        };
//    }

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}