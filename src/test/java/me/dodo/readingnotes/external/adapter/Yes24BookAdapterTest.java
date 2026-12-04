package me.dodo.readingnotes.external.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import me.dodo.readingnotes.dto.book.BookCandidate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class Yes24BookAdapterTest {

    private final Yes24BookAdapter adapter = new Yes24BookAdapter();
    private final ObjectMapper mapper = new ObjectMapper();

    private Yes24BookAdapter.Yes24Response parse(String json) throws Exception {
        return mapper.readValue(json, Yes24BookAdapter.Yes24Response.class);
    }

    private static String wrap(String itemsJson) {
        return "{\"success\":true,\"message\":\"성공\",\"errorCode\":null,"
                + "\"data\":{\"meta\":{\"apiTitle\":\"상품 검색\",\"version\":\"v1\"},"
                + "\"items\":[" + itemsJson + "],\"currentPage\":1,\"pageSize\":20,\"totalCount\":1}}";
    }

    @Test
    @DisplayName("YES24 응답 필드를 BookCandidate로 매핑한다")
    void adapt_mapsFields() throws Exception {
        String json = wrap("{"
                + "\"itemId\":176787,"
                + "\"title\":\"데미안\","
                + "\"author\":\"헤르만 헤세 저/전영애 역\","
                + "\"goodsSortNm\":\"국내도서\","
                + "\"publisher\":\"민음사\","
                + "\"isbn10\":\"8937460440\","
                + "\"isbn13\":\"9788937460449\","
                + "\"shopPrice\":9000,\"salePrice\":8100,"
                + "\"publishDate\":\"20000530\","
                + "\"cover\":\"https://image.yes24.com/goods/176787/L\","
                + "\"link\":\"https://www.yes24.com/product/goods/176787\","
                + "\"contentDetail\":null"
                + "}");

        List<BookCandidate> result = adapter.adapt(parse(json));

        assertThat(result).hasSize(1);
        BookCandidate c = result.get(0);
        assertThat(c.getSource()).isEqualTo("YES24");
        assertThat(c.getTitle()).isEqualTo("데미안");
        assertThat(c.getAuthor()).isEqualTo("헤르만 헤세");
        assertThat(c.getIsbn10()).isEqualTo("8937460440");
        assertThat(c.getIsbn13()).isEqualTo("9788937460449");
        assertThat(c.getPublisher()).isEqualTo("민음사");
        assertThat(c.getPublishedDate()).isEqualTo(LocalDate.of(2000, 5, 30));
        assertThat(c.getThumbnailUrl()).isEqualTo("https://image.yes24.com/goods/176787/L");
        assertThat(c.getExternalId()).isEqualTo("176787");
        assertThat(c.getScore()).isZero();
    }

    @Test
    @DisplayName("출간일은 yyyy-MM-dd 형식도 받는다 (문서 예시 형식)")
    void adapt_dashedDate() throws Exception {
        String json = wrap("{\"title\":\"책\",\"publishDate\":\"2026-05-12\"}");

        assertThat(adapter.adapt(parse(json)).get(0).getPublishedDate()).isEqualTo(LocalDate.of(2026, 5, 12));
    }

    @Test
    @DisplayName("출간일 형식이 잘못되면 null이다")
    void adapt_invalidDate() throws Exception {
        assertThat(adapter.adapt(parse(wrap("{\"title\":\"책\",\"publishDate\":\"20261399\"}"))).get(0).getPublishedDate()).isNull();
        assertThat(adapter.adapt(parse(wrap("{\"title\":\"책\",\"publishDate\":\"2026\"}"))).get(0).getPublishedDate()).isNull();
        assertThat(adapter.adapt(parse(wrap("{\"title\":\"책\",\"publishDate\":\"\"}"))).get(0).getPublishedDate()).isNull();
    }

    @Test
    @DisplayName("itemId가 없으면 externalId로 ISBN13을 사용한다")
    void adapt_externalIdFallsBackToIsbn13() throws Exception {
        BookCandidate c = adapter.adapt(parse(wrap("{\"title\":\"책\",\"isbn13\":\"9788937460449\",\"isbn10\":\"\"}"))).get(0);

        assertThat(c.getExternalId()).isEqualTo("9788937460449");
        assertThat(c.getIsbn10()).isEmpty();
    }

    @Test
    @DisplayName("제목이 비어 있는 항목은 제외한다")
    void adapt_skipsBlankTitle() throws Exception {
        List<BookCandidate> result = adapter.adapt(parse(wrap("{\"title\":\" \"},{\"title\":\"정상 책\"}")));

        assertThat(result).extracting(BookCandidate::getTitle).containsExactly("정상 책");
    }

    @Test
    @DisplayName("응답·data·items가 없으면 빈 리스트를 반환한다")
    void adapt_nullSafe() throws Exception {
        assertThat(adapter.adapt(null)).isEmpty();
        assertThat(adapter.adapt(parse("{\"success\":false,\"errorCode\":\"SEARCH_001\",\"message\":\"검색 결과가 없습니다.\",\"data\":null}"))).isEmpty();
        assertThat(adapter.adapt(parse("{\"success\":true,\"data\":{\"items\":null}}"))).isEmpty();
        assertThat(adapter.adapt(parse(wrap("")))).isEmpty();
    }

    @Test
    @DisplayName("ISBN 길이가 맞지 않으면 빈 문자열로 둔다")
    void adapt_invalidIsbn() throws Exception {
        BookCandidate c = adapter.adapt(parse(wrap("{\"title\":\"책\",\"isbn10\":\"K01\",\"isbn13\":\"123\"}"))).get(0);

        assertThat(c.getIsbn10()).isEmpty();
        assertThat(c.getIsbn13()).isEmpty();
    }

    // ===== 제목 =====

    @Test
    @DisplayName("앞에 붙은 판매 표기 태그는 제거한다")
    void cleanTitle_stripsLeadingTag() {
        assertThat(Yes24BookAdapter.cleanTitle("[예약판매] 소년이 온다")).isEqualTo("소년이 온다");
        assertThat(Yes24BookAdapter.cleanTitle("소년이 온다")).isEqualTo("소년이 온다");
        // 중간·끝의 대괄호는 유지
        assertThat(Yes24BookAdapter.cleanTitle("클린 코드 [개정판]")).isEqualTo("클린 코드 [개정판]");
        // 태그만 있으면 원문 유지
        assertThat(Yes24BookAdapter.cleanTitle("[eBook]")).isEqualTo("[eBook]");
        assertThat(Yes24BookAdapter.cleanTitle("  ")).isNull();
    }

    // ===== 저자 =====

    @Test
    @DisplayName("'저/역' 형식에서 역자를 빼고 저자만 남긴다")
    void parseAuthors_dropsTranslator() {
        assertThat(Yes24BookAdapter.parseAuthors("헤르만 헤세 저/전영애 역")).isEqualTo("헤르만 헤세");
        assertThat(Yes24BookAdapter.parseAuthors("로버트 C. 마틴 저/박재호, 이해영 역")).isEqualTo("로버트 C. 마틴");
    }

    @Test
    @DisplayName("공저자는 모두 남기고, 글·그림 등 저작 역할은 저자로 포함한다")
    void parseAuthors_keepsCreators() {
        assertThat(Yes24BookAdapter.parseAuthors("켄트 벡, 에릭 감마 저/김창준 역")).isEqualTo("켄트 벡, 에릭 감마");
        assertThat(Yes24BookAdapter.parseAuthors("김글 글/이그림 그림")).isEqualTo("김글, 이그림");
        assertThat(Yes24BookAdapter.parseAuthors("백희나 글그림")).isEqualTo("백희나");
        assertThat(Yes24BookAdapter.parseAuthors("홍길동 외 저")).isEqualTo("홍길동");
    }

    @Test
    @DisplayName("감수·해설은 저자에서 제외한다")
    void parseAuthors_dropsSupervisor() {
        assertThat(Yes24BookAdapter.parseAuthors("김작가 저/박감수 감수")).isEqualTo("김작가");
    }

    @Test
    @DisplayName("역할 표기가 없으면 이름 그대로 저자로 본다")
    void parseAuthors_noRole() {
        assertThat(Yes24BookAdapter.parseAuthors("한강")).isEqualTo("한강");
        assertThat(Yes24BookAdapter.parseAuthors("Robert C. Martin")).isEqualTo("Robert C. Martin");
    }

    @Test
    @DisplayName("저자 역할이 하나도 없으면 전체 이름을 반환한다")
    void parseAuthors_onlyTranslator() {
        assertThat(Yes24BookAdapter.parseAuthors("김번역 역")).isEqualTo("김번역");
    }

    @Test
    @DisplayName("빈 값은 null을 반환한다")
    void parseAuthors_blank() {
        assertThat(Yes24BookAdapter.parseAuthors(null)).isNull();
        assertThat(Yes24BookAdapter.parseAuthors("  ")).isNull();
        assertThat(Yes24BookAdapter.parseAuthors(" / ")).isNull();
    }
}
