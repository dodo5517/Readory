package me.dodo.readingnotes.service;

import me.dodo.readingnotes.dto.book.BookCandidate;
import me.dodo.readingnotes.external.BookSearchClient;
import me.dodo.readingnotes.external.client.Yes24BookClient;
import me.dodo.readingnotes.external.client.NlkBookClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotationAwareOrderComparator;
import org.springframework.core.annotation.Order;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookCandidateServiceTest {

    private BookSearchClient primary;   // YES24 자리
    private BookSearchClient secondary; // 국중도 자리
    private BookCandidateService service;

    @BeforeEach
    void setUp() {
        primary = mock(BookSearchClient.class);
        secondary = mock(BookSearchClient.class);
        service = new BookCandidateService(List.of(primary, secondary), mock(BookMatcherService.class));
    }

    private BookCandidate candidate(String source, String title, String author) {
        BookCandidate c = new BookCandidate();
        c.setSource(source);
        c.setTitle(title);
        c.setAuthor(author);
        return c;
    }

    @Test
    @DisplayName("외부 검색 순서는 YES24(1) → 국립중앙도서관(2) 이다")
    void clientOrder_yes24ThenNlk() {
        assertThat(Yes24BookClient.class.getAnnotation(Order.class).value()).isEqualTo(1);
        assertThat(NlkBookClient.class.getAnnotation(Order.class).value()).isEqualTo(2);

        // Spring 이 List<BookSearchClient> 를 주입할 때와 같은 정렬 기준으로 확인
        List<Class<?>> classes = new ArrayList<>(List.of(NlkBookClient.class, Yes24BookClient.class));
        classes.sort(AnnotationAwareOrderComparator.INSTANCE);
        assertThat(classes).containsExactly(Yes24BookClient.class, NlkBookClient.class);
    }

    @Test
    @DisplayName("1순위 결과가 있으면 2순위는 호출하지 않는다")
    void usesPrimaryWhenItHasResults() {
        when(primary.search(any(), any(), anyInt()))
                .thenReturn(List.of(candidate("YES24", "채식주의자", "한강")));

        List<BookCandidate> result = service.findCandidatesExternal("채식주의자", "한강", 10);

        assertThat(result).extracting(BookCandidate::getSource).containsExactly("YES24");
        verify(secondary, never()).search(any(), any(), anyInt());
    }

    @Test
    @DisplayName("1순위가 0건이면 2순위로 폴백한다")
    void fallsBackWhenPrimaryEmpty() {
        when(primary.search(any(), any(), anyInt())).thenReturn(List.of());
        when(secondary.search(any(), any(), anyInt()))
                .thenReturn(List.of(candidate("NLK", "채식주의자", "한강")));

        List<BookCandidate> result = service.findCandidatesExternal("채식주의자", "한강", 10);

        assertThat(result).extracting(BookCandidate::getSource).containsExactly("NLK");
    }

    @Test
    @DisplayName("1순위가 예외를 던져도 2순위로 폴백한다")
    void fallsBackWhenPrimaryThrows() {
        when(primary.search(any(), any(), anyInt())).thenThrow(new RuntimeException("YES24 API error"));
        when(secondary.search(any(), any(), anyInt()))
                .thenReturn(List.of(candidate("NLK", "채식주의자", "한강")));

        List<BookCandidate> result = service.findCandidatesExternal("채식주의자", "한강", 10);

        assertThat(result).extracting(BookCandidate::getSource).containsExactly("NLK");
    }

    @Test
    @DisplayName("모든 소스가 실패하면 빈 리스트를 반환한다")
    void emptyWhenAllFail() {
        when(primary.search(any(), any(), anyInt())).thenThrow(new RuntimeException("x"));
        when(secondary.search(any(), any(), anyInt())).thenReturn(List.of());

        assertThat(service.findCandidatesExternal("없는책", null, 10)).isEmpty();
    }

    @Test
    @DisplayName("결과는 제목·저자 유사도 점수 내림차순으로 정렬된다")
    void sortsByScore() {
        when(primary.search(any(), any(), anyInt())).thenReturn(List.of(
                candidate("YES24", "전혀 다른 책", "다른 사람"),
                candidate("YES24", "채식주의자", "한강")
        ));

        List<BookCandidate> result = service.findCandidatesExternal("채식주의자", "한강", 10);

        assertThat(result.get(0).getTitle()).isEqualTo("채식주의자");
        assertThat(result.get(0).getScore()).isGreaterThan(result.get(1).getScore());
    }
}
