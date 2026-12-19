package com.example.sampleec.presentation.controller;

import com.example.sampleec.authentication.entity.Role;
import com.example.sampleec.authentication.entity.User;
import com.example.sampleec.authentication.service.AuthApplicationService;
import com.example.sampleec.presentation.advice.GlobalExceptionHandler;
import com.example.sampleec.presentation.config.JwtConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ログイン API のパスワード長の上限を HTTP の振る舞いで確かめる。
 *
 * BCrypt はパスワードの先頭 72 バイトしか使わないため、73 バイト以上は
 * 認証処理に渡す前に 400 で弾く。上限は文字数ではなく UTF-8 のバイト数で数える。
 *
 * Spring コンテキストは起動せず、standaloneSetup でコントローラーと
 * GlobalExceptionHandler だけを組み立てる（Bean Validation は standaloneSetup でも動く）。
 * どの仕組み（アノテーション名など）で上限をかけるかは問わない。
 */
class AuthControllerLoginValidationTest {

    private static final String EMAIL = "test@example.com";

    private final ObjectMapper objectMapper = new ObjectMapper();

    private AuthApplicationService authApplicationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        authApplicationService = mock(AuthApplicationService.class);
        JwtConfig jwtConfig = mock(JwtConfig.class);

        User user = User.builder()
                .id("user-1")
                .email(EMAIL)
                .passwordHash("$2a$hash")
                .name("山田 太郎")
                .role(Role.BUYER)
                .build();
        // 認証処理まで届いた場合は成功（200）を返すようにしておく
        when(authApplicationService.login(anyString(), anyString())).thenReturn(user);
        when(jwtConfig.generateToken(anyString())).thenReturn("dummy-token");

        mockMvc = MockMvcBuilders
                .standaloneSetup(new AuthController(authApplicationService, jwtConfig))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    /** 73 バイト以上になるパスワード。文字数が 72 以下でもバイト数で弾かれることを含める。 */
    static Stream<Arguments> tooLongPasswords() {
        return Stream.of(
                Arguments.of("ASCII 73 文字（73 バイト）", "a".repeat(73)),
                Arguments.of("日本語 25 文字（75 バイト）", "あ".repeat(25)),
                Arguments.of("ちょうど 72 文字で 73 バイト（ASCII 71 文字 + é）", "a".repeat(71) + "é")
        );
    }

    /** ちょうど 72 バイトのパスワード。 */
    static Stream<Arguments> maxLengthPasswords() {
        return Stream.of(
                Arguments.of("ASCII 72 文字（72 バイト）", "a".repeat(72)),
                Arguments.of("日本語 24 文字（72 バイト）", "あ".repeat(24))
        );
    }

    @ParameterizedTest(name = "{0} は 400 で弾き、認証処理を呼ばない")
    @MethodSource("tooLongPasswords")
    @DisplayName("73 バイト以上のパスワードは 400 を返し、認証処理を呼ばない")
    void rejectsPasswordLongerThan72Bytes(String label, String password) throws Exception {
        // 前提の確認：テストデータが意図したバイト数になっている
        assertThat(password.getBytes(StandardCharsets.UTF_8).length).isGreaterThan(72);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(EMAIL, password)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").isNotEmpty());

        verifyNoInteractions(authApplicationService);
    }

    @ParameterizedTest(name = "{0} は認証処理まで届く")
    @MethodSource("maxLengthPasswords")
    @DisplayName("ちょうど 72 バイトのパスワードはバリデーションで弾かず、認証処理まで届く")
    void acceptsPasswordOf72Bytes(String label, String password) throws Exception {
        assertThat(password.getBytes(StandardCharsets.UTF_8).length).isEqualTo(72);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(EMAIL, password)))
                .andExpect(status().isOk());

        verify(authApplicationService).login(EMAIL, password);
    }

    @Test
    @DisplayName("（前提確認）standaloneSetup でも Bean Validation が動き、空のパスワードは 400 になる")
    void blankPasswordIsRejected() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(EMAIL, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());

        verifyNoInteractions(authApplicationService);
    }

    private byte[] body(String email, String password) throws Exception {
        // UTF-8 の JSON として送る（日本語などのマルチバイト文字をそのまま含める）
        return objectMapper.writeValueAsBytes(Map.of("email", email, "password", password));
    }
}
