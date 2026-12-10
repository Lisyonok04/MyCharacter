package ru.mycharacter.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthRequest(
        @NotBlank(message = "Укажите почту")
        @Email(message = "Почта выглядит некорректно")
        @Size(max = 128, message = "Почта слишком длинная")
        String email,

        @NotBlank(message = "Укажите пароль")
        @Size(min = 4, max = 64, message = "Пароль от 4 до 64 символов")
        String password
) {
}
