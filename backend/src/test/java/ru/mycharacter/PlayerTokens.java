package ru.mycharacter;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

final class PlayerTokens {
    static RequestPostProcessor forSubject(String subject) {
        return jwt().jwt(token -> token.issuer("https://test.local/realm").subject(subject))
                .authorities(new SimpleGrantedAuthority("SCOPE_character.play"));
    }
}
