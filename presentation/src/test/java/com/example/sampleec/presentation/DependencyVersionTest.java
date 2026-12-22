package com.example.sampleec.presentation;

import org.apache.catalina.util.ServerInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.SpringSecurityCoreVersion;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 実行時のクラスパスに載っている依存の版数が、既知の脆弱性の修正版以上であることを確かめる。
 *
 * build.gradle の記述ではなく、実際に読み込まれた jar の版数を見る。
 * 版数は文字列ではなく数値として比較する（"10.1.9" < "10.1.63" を正しく扱うため）。
 */
class DependencyVersionTest {

    @Test
    @DisplayName("spring-security-core は 6.4.4 以上")
    void springSecurityCoreIsAtLeast_6_4_4() {
        String version = SpringSecurityCoreVersion.getVersion();

        assertThat(version).as("spring-security-core の版数が取得できること").isNotBlank();
        assertThat(compareVersions(version, "6.4.4"))
                .as("spring-security-core %s は 6.4.4 以上であること", version)
                .isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("組み込み Tomcat（tomcat-embed-core）は 10.1.63 以上")
    void tomcatEmbedCoreIsAtLeast_10_1_63() {
        // 例: "10.1.20.0"
        String version = ServerInfo.getServerNumber();

        assertThat(version).as("tomcat-embed-core の版数が取得できること").isNotBlank();
        assertThat(compareVersions(version, "10.1.63"))
                .as("tomcat-embed-core %s は 10.1.63 以上であること", version)
                .isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("（前提確認）版数の比較は数値で行う")
    void compareVersionsIsNumeric() {
        assertThat(compareVersions("10.1.9", "10.1.63")).isNegative();
        assertThat(compareVersions("10.1.63.0", "10.1.63")).isZero();
        assertThat(compareVersions("6.5.0", "6.4.4")).isPositive();
        assertThat(compareVersions("6.4.4-RC1", "6.4.4")).isZero();
    }

    /**
     * 版数を数値の並びとして比較する。足りない桁は 0 とみなし、数字以外の接尾辞（-RC1 など）は無視する。
     *
     * @return a が小さければ負、等しければ 0、大きければ正
     */
    static int compareVersions(String a, String b) {
        List<Integer> left = numericParts(a);
        List<Integer> right = numericParts(b);
        int length = Math.max(left.size(), right.size());
        for (int i = 0; i < length; i++) {
            int l = i < left.size() ? left.get(i) : 0;
            int r = i < right.size() ? right.get(i) : 0;
            if (l != r) {
                return Integer.compare(l, r);
            }
        }
        return 0;
    }

    private static List<Integer> numericParts(String version) {
        // 先頭の「数字.数字...」の部分だけを取り出す
        Matcher matcher = Pattern.compile("^(\\d+(?:\\.\\d+)*)").matcher(version.trim());
        if (!matcher.find()) {
            throw new IllegalArgumentException("版数として解釈できません: " + version);
        }
        List<Integer> parts = new ArrayList<>();
        for (String part : matcher.group(1).split("\\.")) {
            parts.add(Integer.parseInt(part));
        }
        return parts;
    }
}
