package me.dodo.readingnotes.external.client;

import me.dodo.readingnotes.dto.book.BookCandidate;
import me.dodo.readingnotes.external.BookSearchClient;
import me.dodo.readingnotes.external.adapter.Yes24BookAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * YES24 Open API 도서 검색 클라이언트 (외부 검색 1순위).
 * - 검색: GET /v1/goods/itemList (국내도서에서 0건이면 외국도서 검색)
 * - ISBN 단건 조회: GET /v1/goods/itemDetail?searchType=ISBN13 (캐시 갱신 배치용)
 * - 인증: X-Api-Key 헤더 (URL에 키가 실리지 않아 예외 메시지·접근 로그에 노출되지 않음)
 * - 한도: 초당 5회, 일 5,000회 → 호출 사이 최소 간격(min-interval-ms)을 둔다.
 *
 * API 키가 설정되지 않은 경우 호출하지 않고 빈 결과를 반환해,
 * 폴백 체인의 다음 클라이언트(국립중앙도서관)로 넘어가게 한다.
 */
@Component
@Order(1)
public class Yes24BookClient implements BookSearchClient {
    private static final Logger log = LoggerFactory.getLogger(Yes24BookClient.class);

    private static final String API_KEY_HEADER = "X-Api-Key";
    // 검색 대상 순서: 국내도서 → 외국도서. ("ALL" 은 음반·DVD·전자책이 섞여 결과 자리를 차지하므로 쓰지 않는다.)
    private static final List<String> SEARCH_CATEGORIES = List.of("BOOK", "FOREIGN");
    private static final String SORT = "RELATION"; // 정확도순
    // 결과 없음을 뜻하는 오류 코드 (404 또는 200 봉투의 success=false 로 온다)
    private static final Set<String> NOT_FOUND_CODES = Set.of("SEARCH_001", "GOODS_001", "GOODS_002");

    private final RestClient restClient;
    private final Yes24BookAdapter adapter;
    private final String apiKey;
    private final long minIntervalMillis;
    private long lastCallAt = 0L;

    public Yes24BookClient(
            @Qualifier("yes24BookRestClient") RestClient restClient,
            Yes24BookAdapter adapter,
            @Value("${external.yes24.book.api-key:}") String apiKey,
            @Value("${external.yes24.book.min-interval-ms:250}") long minIntervalMillis) {
        this.restClient = restClient;
        this.adapter = adapter;
        this.apiKey = apiKey;
        this.minIntervalMillis = Math.max(0L, minIntervalMillis);
        if (!isEnabled()) {
            log.warn("YES24 API 키가 비어있어 YES24 도서 검색을 건너뜁니다. (EXTERNAL_YES24_BOOK_API_KEY)");
        }
    }

    public boolean isEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    @Override
    public List<BookCandidate> search(String rawTitle, String rawAuthor, int limit) {
        if (!isEnabled()) return List.of();

        String title = normalizeTitleForQuery(rawTitle);
        if (title.isBlank()) return List.of(); // 빈 검색어는 PARAM_003 이므로 호출하지 않음
        int pageSize = normalizeLimit(limit);
        String author = normalizeAuthorForQuery(rawAuthor);

        for (String category : SEARCH_CATEGORIES) {
            List<BookCandidate> result = searchInCategory(category, title, author, pageSize);
            if (!result.isEmpty()) {
                return result;
            }
            log.debug("YES24 {} 결과 없음.", category);
        }
        return List.of();
    }

    // 한 카테고리(국내/외국) 안에서 "제목 작가" → "제목" 순으로 검색
    private List<BookCandidate> searchInCategory(String category, String title, String author, int pageSize) {
        // 1차: 제목+작가
        if (author != null) {
            List<BookCandidate> result = adapter.adapt(fetchSearch(category, title + " " + author, pageSize));
            if (!result.isEmpty()) {
                return result;
            }
            log.debug("YES24 {} 1차(제목+작가) 결과 없음. 제목만으로 재시도.", category);
        }
        // 2차: 제목만
        return adapter.adapt(fetchSearch(category, title, pageSize));
    }

    // ISBN13으로 단일 도서 조회 (캐시 갱신 시 정확한 동일 도서 재조회용)
    public List<BookCandidate> searchByIsbn(String isbn13) {
        if (!isEnabled() || isbn13 == null || isbn13.isBlank()) return List.of();

        Yes24BookAdapter.Yes24Response response = call("itemDetail", uri -> uri.path("/v1/goods/itemDetail")
                .queryParam("searchType", "ISBN13")
                .queryParam("query", isbn13.trim())
                .build());
        return adapter.adapt(response);
    }

    // pageSize 를 1~50 으로 정규화 (API 허용 범위는 1~100)
    private int normalizeLimit(int limit) {
        return Math.min(Math.max(limit, 1), 50);
    }

    // 괄호/대괄호 안 부가 표기(예: "(큰글자도서)", "[eBook]")를 제거해 0건이 되는 것을 줄인다.
    private String normalizeTitleForQuery(String rawTitle) {
        if (rawTitle == null) return "";
        String t = rawTitle.replaceAll("[\\(\\[][^\\)\\]]*[\\)\\]]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return t.isEmpty() ? rawTitle.trim() : t;
    }

    // 작가는 첫 번째 인명만 사용하고 역할어(지음/저 등)·괄호 표기를 제거한다.
    private String normalizeAuthorForQuery(String rawAuthor) {
        if (rawAuthor == null || rawAuthor.isBlank()) return null;
        String a = rawAuthor.split("[,/·&;]")[0]
                .replaceAll("[\\(\\[][^\\)\\]]*[\\)\\]]", " ")
                .replaceAll("\\s*(지음|옮김|엮음|그림|감수|글|외|저|역|편)\\s*$", "")
                .replaceAll("\\s+", " ")
                .trim();
        return a.isEmpty() ? null : a;
    }

    private Yes24BookAdapter.Yes24Response fetchSearch(String category, String query, int pageSize) {
        return call("itemList", uri -> uri.path("/v1/goods/itemList")
                .queryParam("query", query)
                .queryParam("category", category)
                .queryParam("sort", SORT)
                .queryParam("page", 1)
                .queryParam("pageSize", pageSize)
                .build());
    }

    // 결과 없음(404 / NOT_FOUND_CODES)은 null(=빈 결과), 그 외 오류는 예외를 던져 다음 소스로 폴백시킨다.
    private Yes24BookAdapter.Yes24Response call(String op, Function<UriBuilder, URI> uriFunction) {
        throttle();
        Yes24BookAdapter.Yes24Response response = restClient.get()
                .uri(uriFunction)
                .header(API_KEY_HEADER, apiKey)
                .exchange((req, res) -> {
                    int status = res.getStatusCode().value();
                    if (status == 404) {
                        log.debug("YES24 {} 결과 없음(404)", op);
                        return null;
                    }
                    if (res.getStatusCode().isError()) {
                        String body = new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        throw new RuntimeException("YES24 API error: " + res.getStatusCode() + " - " + body);
                    }
                    return res.bodyTo(Yes24BookAdapter.Yes24Response.class);
                });

        // 200 이어도 봉투의 success=false 면 실패
        if (response != null && Boolean.FALSE.equals(response.success)) {
            if (response.errorCode != null && NOT_FOUND_CODES.contains(response.errorCode)) {
                return null;
            }
            throw new RuntimeException("YES24 API error: code=" + response.errorCode + " - " + response.message);
        }
        return response;
    }

    // 초당 호출 한도(5회) 보호: 직전 호출 후 minIntervalMillis 가 지나지 않았으면 기다린다.
    private synchronized void throttle() {
        if (minIntervalMillis <= 0) return;
        long waitMillis = lastCallAt + minIntervalMillis - System.currentTimeMillis();
        if (waitMillis > 0) {
            try {
                Thread.sleep(waitMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("YES24 호출 대기 중 인터럽트", e);
            }
        }
        lastCallAt = System.currentTimeMillis();
    }
}
