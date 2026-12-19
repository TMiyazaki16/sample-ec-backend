package com.example.sampleec.presentation.request;

import com.example.sampleec.presentation.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * ログインリクエスト。
 */
public record LoginRequest(
        @NotBlank(message = "メールアドレスは必須です")
        @Email(message = "メールアドレスの形式が正しくありません")
        String email,

        // BCrypt が扱えるのはパスワードの先頭 72 バイトまで。超える入力は入口で 400 にする。
        // マルチバイト文字があるため @Size（文字数）ではなく UTF-8 のバイト数で数える。
        @NotBlank(message = "パスワードは必須です")
        @MaxUtf8Bytes(value = 72, message = "パスワードは72バイト以内で入力してください")
        String password
) {
}
