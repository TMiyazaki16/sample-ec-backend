package com.example.sampleec.authentication.service;

import com.example.sampleec.authentication.entity.Role;
import com.example.sampleec.authentication.entity.User;
import com.example.sampleec.authentication.repository.UserRepository;
import com.example.sampleec.common.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * JWT の発行・検証は presentation 層の責務のため対象外。
 * ここではリポジトリと PasswordEncoder をモックしてログイン判定のみを確認する。
 */
@ExtendWith(MockitoExtension.class)
class AuthApplicationServiceTest {

    private static final String INVALID_CREDENTIALS = "メールアドレスまたはパスワードが正しくありません";

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @InjectMocks
    AuthApplicationService authApplicationService;

    private final User user = User.builder()
            .id("user-1")
            .email("test@example.com")
            .passwordHash("$2a$hash")
            .name("山田 太郎")
            .role(Role.BUYER)
            .build();

    @Test
    @DisplayName("メールアドレスとパスワードが正しければユーザーを返す")
    void loginSucceeds() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "$2a$hash")).thenReturn(true);

        assertThat(authApplicationService.login("test@example.com", "password123")).isSameAs(user);
    }

    @Test
    @DisplayName("パスワード不一致は 401")
    void loginFailsWithWrongPassword() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "$2a$hash")).thenReturn(false);

        assertThatThrownBy(() -> authApplicationService.login("test@example.com", "wrong"))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(e.getMessage()).isEqualTo(INVALID_CREDENTIALS);
                });
    }

    @Test
    @DisplayName("存在しないユーザーも同じメッセージの 401（ユーザー列挙を防ぐ）。パスワード照合はしない")
    void loginFailsForUnknownUser() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authApplicationService.login("nobody@example.com", "password123"))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(e.getMessage()).isEqualTo(INVALID_CREDENTIALS);
                });
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    @DisplayName("findById: 存在すれば返す")
    void findByIdReturnsUser() {
        when(userRepository.findById("user-1")).thenReturn(Optional.of(user));

        assertThat(authApplicationService.findById("user-1")).isSameAs(user);
    }

    @Test
    @DisplayName("findById: 存在しなければ 401")
    void findByIdFailsForUnknownUser() {
        when(userRepository.findById("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authApplicationService.findById("ghost"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }
}
