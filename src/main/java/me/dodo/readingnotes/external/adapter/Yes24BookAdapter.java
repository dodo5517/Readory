package me.dodo.readingnotes.external.adapter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import me.dodo.readingnotes.dto.book.BookCandidate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * YES24 Open API(/v1/goods/itemList, /v1/goods/itemDetail) 응답을 BookCandidate로 변환.
 *
 * YES24 응답의 특징
 * - 봉투: { success, message, data: { items[], currentPage, pageSize, totalCount }, errorCode }
 *   검색·ISBN 조회 모두 data.items[] 목록 형태로 온다.
 * - author: "헤르만 헤세 저/전영애 역", "로버트 C. 마틴 저/박재호, 이해영 역" 형식.
 *   "/"로 역할 묶음이 나뉘고, 묶음 끝 단어가 역할어다. 역자·감수 등은 제외하고 저자 이름만 ", "로 합친다.
 * - publishDate: 실제 응답은 yyyyMMdd, 문서 예시는 yyyy-MM-dd. 둘 다 받는다.
 * - isbn10, isbn13 이 따로 온다.
 */
@Component
public class Yes24BookAdapter implements BookApiAdapter<Yes24BookAdapter.Yes24Response> {
    private static final Logger log = LoggerFactory.getLogger(Yes24BookAdapter.class);
    private static final DateTimeFormatter COMPACT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    // 묶음 끝에 붙는 역할어
    private static final Set<String> ROLES = Set.of(
            "저", "지음", "글", "그림", "글그림", "글·그림", "사진", "편", "엮음", "편저", "공저", "원저", "원작", "기획",
            "역", "옮김", "번역", "편역", "역주", "감수", "해설");
    // 저자로 보지 않는 역할어 (카카오 authors 와 비슷한 범위로 맞추기 위함)
    private static final Set<String> NON_AUTHOR_ROLES = Set.of("역", "옮김", "번역", "편역", "역주", "감수", "해설");

    @Override
    public List<BookCandidate> adapt(Yes24Response response) {
        if (response == null || response.data == null || response.data.items == null) {
            return List.of();
        }

        return response.data.items.stream()
                .map(this::toCandidateSafe)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    @Override
    public String getSource() {
        return "YES24";
    }

    private BookCandidate toCandidateSafe(Item item) {
        if (item == null) return null;

        String title = cleanTitle(item.title);
        if (title == null) {
            log.debug("yes24 book api: title is null/blank. raw={}", item);
            return null; // 제목 없으면 후보 제외
        }

        BookCandidate c = new BookCandidate();
        c.setSource(getSource());
        c.setTitle(title);
        c.setAuthor(parseAuthors(item.author));

        String isbn10 = cleanIsbn(item.isbn10, 10);
        String isbn13 = cleanIsbn(item.isbn13, 13);
        c.setIsbn10(defaultStr(isbn10));
        c.setIsbn13(defaultStr(isbn13));

        c.setPublisher(defaultStr(trimToNull(item.publisher)));
        c.setPublishedDate(parseDate(item.publishDate));
        c.setThumbnailUrl(defaultStr(trimToNull(item.cover)));

        // externalId: YES24 상품 번호(itemId) 우선, 없으면 ISBN13
        String itemId = item.itemId == null ? null : String.valueOf(item.itemId);
        c.setExternalId(defaultStr(itemId != null ? itemId : isbn13));

        c.setScore(0.0);

        log.debug("yes24Book BookCandidate: {}", c);
        return c;
    }

    // ===== Util =====

    // 앞에 붙는 판매 표기 태그(예: "[예약판매] 제목", "[특가] 제목")를 제거. 남는 게 없으면 원문 사용.
    static String cleanTitle(String raw) {
        String t = trimToNull(raw);
        if (t == null) return null;
        String stripped = t.replaceFirst("^\\[[^\\]]*\\]\\s*", "").trim();
        return stripped.isEmpty() ? t : stripped;
    }

    /**
     * YES24 author 문자열에서 저자 이름만 추출.
     * 예) "헤르만 헤세 저/전영애 역" -> "헤르만 헤세"
     *     "로버트 C. 마틴 저/박재호, 이해영 역" -> "로버트 C. 마틴"
     *     "백희나 글그림" -> "백희나",  "한강" -> "한강"
     * 저자 역할이 하나도 없으면(예: 역자만 있음) 전체 이름을 반환한다.
     */
    static String parseAuthors(String raw) {
        String s = trimToNull(raw);
        if (s == null) return null;

        List<String> authors = new ArrayList<>();
        List<String> all = new ArrayList<>();

        for (String segment : s.split("/")) {
            String seg = segment.trim();
            if (seg.isEmpty()) continue;

            String role = null;
            int lastSpace = seg.lastIndexOf(' ');
            if (lastSpace > 0 && ROLES.contains(seg.substring(lastSpace + 1))) {
                role = seg.substring(lastSpace + 1);
                seg = seg.substring(0, lastSpace).trim();
            }

            List<String> names = Arrays.stream(seg.split(","))
                    .map(String::trim)
                    .map(n -> n.replaceAll("\\s+외$", "").trim()) // "홍길동 외" -> "홍길동"
                    .filter(n -> !n.isEmpty())
                    .toList();

            all.addAll(names);
            if (role == null || !NON_AUTHOR_ROLES.contains(role)) {
                authors.addAll(names);
            }
        }

        List<String> picked = authors.isEmpty() ? all : authors;
        String joined = picked.stream().distinct().collect(Collectors.joining(", "));
        return joined.isEmpty() ? null : joined;
    }

    private static String cleanIsbn(String raw, int expectedLength) {
        if (raw == null) return null;
        String cleaned = raw.replaceAll("[^0-9Xx]", "").toUpperCase();
        return cleaned.length() == expectedLength ? cleaned : null;
    }

    private static String defaultStr(String s) {
        return s == null ? "" : s;
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    // yyyyMMdd 또는 yyyy-MM-dd 파싱. 그 외는 null.
    private LocalDate parseDate(String dateStr) {
        try {
            if (dateStr == null) return null;
            String digits = dateStr.replaceAll("[^0-9]", "");
            if (digits.length() < 8) return null;
            return LocalDate.parse(digits.substring(0, 8), COMPACT_DATE);
        } catch (Exception e) {
            log.debug("Failed to parse yes24 date: {}", dateStr);
            return null;
        }
    }

    // ===== DTO =====

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Yes24Response {
        public Boolean success;
        public String message;
        public PagedData data;
        public String errorCode;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PagedData {
        public List<Item> items;
        public Integer currentPage;
        public Integer pageSize;
        public Integer totalCount;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Item {
        public Long itemId;
        public String title;
        public String author;
        public String publisher;
        public String isbn10;
        public String isbn13;
        public String publishDate;  // yyyyMMdd (문서 예시는 yyyy-MM-dd)
        public String cover;        // 표지 이미지 URL
        public String link;
        public String goodsSortNm;  // 상품 분류명 (예: "국내도서-소설/시/희곡")

        @Override
        public String toString() {
            return "Item{title='" + title + "', author='" + author + "', isbn13='" + isbn13 + "'}";
        }
    }
}
