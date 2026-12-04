package me.dodo.readingnotes.external.client;

import me.dodo.readingnotes.dto.book.BookCandidate;
import me.dodo.readingnotes.external.adapter.Yes24BookAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class Yes24BookClientTest {

    private static final String BASE = "https://apis.yes24.com";
    private static final String SEARCH = BASE + "/v1/goods/itemList";
    private static final String DETAIL = BASE + "/v1/goods/itemDetail";

    private static final String ONE_ITEM = "{\"success\":true,\"message\":\"성공\",\"errorCode\":null,"
            + "\"data\":{\"items\":[{\"itemId\":176787,\"title\":\"데미안\","
            + "\"author\":\"헤르만 헤세 저/전영애 역\",\"publisher\":\"민음사\","
            + "\"isbn10\":\"8937460440\",\"isbn13\":\"9788937460449\",\"publishDate\":\"20000530\","
            + "\"cover\":\"https://image.yes24.com/goods/176787/L\"}],"
            + "\"currentPage\":1,\"pageSize\":20,\"totalCount\":1}}";
    private static final String EMPTY_ITEMS = "{\"success\":true,\"data\":{\"items\":[],\"totalCount\":0}}";
    private static final String NOT_FOUND = "{\"success\":false,\"errorCode\":\"SEARCH_001\",\"message\":\"검색 결과가 없습니다.\",\"data\":null}";

    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private Yes24BookClient client;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        client = newClient("TEST_KEY", 0);
    }

    private Yes24BookClient newClient(String key, long minIntervalMillis) {
        return new Yes24BookClient(builder.build(), new Yes24BookAdapter(), key, minIntervalMillis);
    }

    @Test
    @DisplayName("itemList 요청을 구성하고(X-Api-Key 헤더) 응답을 BookCandidate로 반환한다")
    void search_buildsRequestAndParsesResponse() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Api-Key", "TEST_KEY"))
                .andExpect(queryParam("query", "Demian"))
                .andExpect(queryParam("category", "BOOK"))
                .andExpect(queryParam("sort", "RELATION"))
                .andExpect(queryParam("page", "1"))
                .andExpect(queryParam("pageSize", "5"))
                .andExpect(request -> assertThat(request.getURI().getQuery()).doesNotContain("TEST_KEY"))
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        List<BookCandidate> result = client.search("Demian", null, 5);

        server.verify();
        assertThat(result).hasSize(1);
        BookCandidate c = result.get(0);
        assertThat(c.getSource()).isEqualTo("YES24");
        assertThat(c.getTitle()).isEqualTo("데미안");
        assertThat(c.getAuthor()).isEqualTo("헤르만 헤세");
        assertThat(c.getIsbn13()).isEqualTo("9788937460449");
        assertThat(c.getExternalId()).isEqualTo("176787");
    }

    @Test
    @DisplayName("작가가 있으면 1차로 '제목 작가'를 검색어로 보낸다")
    void search_sendsTitleAndAuthorOnFirstTry() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(request -> assertThat(request.getURI().getQuery()).contains("query=Demian Hesse"))
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        List<BookCandidate> result = client.search("Demian", "Hesse 지음", 5);

        server.verify(); // 1차에서 결과가 나오면 추가 호출 없음
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("한글 검색어도 그대로 전달된다 (이중 인코딩 없음)")
    void search_encodesKoreanOnce() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(request -> {
                    assertThat(request.getURI().getQuery()).contains("query=데미안 헤르만 헤세");
                    assertThat(request.getURI().getRawQuery()).doesNotContain("%25"); // %가 다시 인코딩되면 %25
                })
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        client.search("데미안", "헤르만 헤세", 5);

        server.verify();
    }

    @Test
    @DisplayName("제목+작가가 0건(404)이면 제목만으로 재시도한다")
    void search_fallsBackToTitleOnly() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("category", "BOOK"))
                .andExpect(request -> assertThat(request.getURI().getQuery()).contains("query=Demian Hesse"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body(NOT_FOUND));
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("category", "BOOK"))
                .andExpect(queryParam("query", "Demian"))
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        List<BookCandidate> result = client.search("Demian", "Hesse", 5);

        server.verify();
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("국내도서에서 0건이면 외국도서에서 같은 순서(제목+작가 → 제목)로 다시 찾는다")
    void search_fallsBackToForeign() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("category", "BOOK"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body(NOT_FOUND));
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("category", "BOOK"))
                .andRespond(withSuccess(EMPTY_ITEMS, MediaType.APPLICATION_JSON)); // 빈 items 도 0건으로 본다
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("category", "FOREIGN"))
                .andExpect(request -> assertThat(request.getURI().getQuery()).contains("query=Demian Hesse"))
                .andRespond(withSuccess(NOT_FOUND, MediaType.APPLICATION_JSON)); // 200 + success=false 도 0건
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("category", "FOREIGN"))
                .andExpect(queryParam("query", "Demian"))
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        List<BookCandidate> result = client.search("Demian", "Hesse", 5);

        server.verify();
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("모든 카테고리에서 0건이면 빈 리스트를 반환한다 (예외 아님)")
    void search_emptyWhenAllNotFound() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("category", "BOOK"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).body(NOT_FOUND));
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("category", "FOREIGN"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).body(NOT_FOUND));

        assertThat(client.search("NoSuchBook", null, 5)).isEmpty();
        server.verify();
    }

    @Test
    @DisplayName("국내도서에서 찾으면 외국도서는 검색하지 않는다")
    void search_doesNotSearchForeignWhenBookFound() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("category", "BOOK"))
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        client.search("Demian", null, 5);

        server.verify(); // 추가 호출이 있으면 실패
    }

    @Test
    @DisplayName("질의용 제목은 괄호 표기를 제거해 정규화한다")
    void search_normalizesTitleForQuery() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("query", "Clean"))
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        client.search("Clean (10th Edition)", null, 5);

        server.verify();
    }

    @Test
    @DisplayName("limit은 1~50으로 정규화된다")
    void search_normalizesLimit() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("pageSize", "50"))
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith(SEARCH)))
                .andExpect(queryParam("pageSize", "1"))
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        client.search("Clean", null, 999);
        client.search("Clean", null, 0);

        server.verify();
    }

    @Test
    @DisplayName("제목이 비어 있으면 호출하지 않는다")
    void search_blankTitle() {
        server.expect(never(), requestTo(startsWith(BASE)));

        assertThat(client.search(null, "Hesse", 5)).isEmpty();
        assertThat(client.search("  ", null, 5)).isEmpty();
        server.verify();
    }

    @Test
    @DisplayName("인증 오류(401)는 예외를 던져 다음 소스로 폴백시킨다")
    void search_throwsOnUnauthorized() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"success\":false,\"errorCode\":\"AUTH_002\",\"message\":\"유효하지 않은 API Key입니다.\",\"data\":null}"));

        assertThatThrownBy(() -> client.search("Clean", null, 5))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("YES24 API error")
                .hasMessageContaining("AUTH_002");
    }

    @Test
    @DisplayName("호출 한도 초과(429)는 예외를 던진다")
    void search_throwsOnRateLimit() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"success\":false,\"errorCode\":\"RATE_002\",\"message\":\"일일 호출 허용량을 초과했습니다.\",\"data\":null}"));

        assertThatThrownBy(() -> client.search("Clean", null, 5))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("RATE_002");
    }

    @Test
    @DisplayName("200 이어도 결과 없음이 아닌 오류 코드면 예외를 던진다")
    void search_throwsOnEnvelopeError() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andRespond(withSuccess("{\"success\":false,\"errorCode\":\"INTERNAL_ERROR\",\"message\":\"서버 내부 오류\",\"data\":null}",
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.search("Clean", null, 5))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("INTERNAL_ERROR");
    }

    @Test
    @DisplayName("서버 오류(5xx)는 예외를 던진다")
    void search_throwsOnServerError() {
        server.expect(requestTo(startsWith(SEARCH)))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.search("Clean", null, 5))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("YES24 API error");
    }

    @Test
    @DisplayName("API 키가 비어 있으면 호출하지 않고 빈 결과를 반환한다")
    void search_skipsWhenKeyMissing() {
        Yes24BookClient noKey = newClient("  ", 0);
        server.expect(never(), requestTo(startsWith(BASE)));

        assertThat(noKey.isEnabled()).isFalse();
        assertThat(noKey.search("Clean", "Kim", 5)).isEmpty();
        assertThat(noKey.searchByIsbn("9788937460449")).isEmpty();
        server.verify();
    }

    @Test
    @DisplayName("ISBN13 단건 조회는 itemDetail(searchType=ISBN13)을 호출한다")
    void searchByIsbn_callsItemDetail() {
        server.expect(requestTo(startsWith(DETAIL)))
                .andExpect(header("X-Api-Key", "TEST_KEY"))
                .andExpect(queryParam("searchType", "ISBN13"))
                .andExpect(queryParam("query", "9788937460449"))
                .andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        List<BookCandidate> result = client.searchByIsbn(" 9788937460449 ");

        server.verify();
        assertThat(result).extracting(BookCandidate::getIsbn13).containsExactly("9788937460449");
    }

    @Test
    @DisplayName("ISBN 미매칭(404 GOODS_002)이면 빈 리스트를 반환한다")
    void searchByIsbn_notFound() {
        server.expect(requestTo(startsWith(DETAIL)))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"success\":false,\"errorCode\":\"GOODS_002\",\"message\":\"ISBN13에 해당하는 상품을 찾을 수 없습니다.\",\"data\":null}"));

        assertThat(client.searchByIsbn("9788937460449")).isEmpty();
        server.verify();
    }

    @Test
    @DisplayName("ISBN이 비어 있으면 호출하지 않는다")
    void searchByIsbn_blankIsbn() {
        server.expect(never(), requestTo(startsWith(BASE)));

        assertThat(client.searchByIsbn(null)).isEmpty();
        assertThat(client.searchByIsbn(" ")).isEmpty();
        server.verify();
    }

    @Test
    @DisplayName("연속 호출 사이에 최소 간격을 둔다 (초당 한도 보호)")
    void throttle_waitsBetweenCalls() {
        Yes24BookClient throttled = newClient("TEST_KEY", 150);
        server.expect(requestTo(startsWith(DETAIL))).andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith(DETAIL))).andRespond(withSuccess(ONE_ITEM, MediaType.APPLICATION_JSON));

        long start = System.nanoTime();
        throttled.searchByIsbn("9788937460449");
        throttled.searchByIsbn("9788937460449");
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

        server.verify();
        assertThat(elapsedMillis).isGreaterThanOrEqualTo(140);
    }
}
