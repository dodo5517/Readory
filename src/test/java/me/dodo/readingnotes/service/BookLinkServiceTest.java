package me.dodo.readingnotes.service;

import me.dodo.readingnotes.domain.Book;
import me.dodo.readingnotes.domain.BookSourceLink;
import me.dodo.readingnotes.domain.ReadingRecord;
import me.dodo.readingnotes.dto.book.LinkBookRequest;
import me.dodo.readingnotes.repository.BookRepository;
import me.dodo.readingnotes.repository.BookSourceLinkRepository;
import me.dodo.readingnotes.repository.ReadingRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookLinkServiceTest {

    @Mock
    BookRepository bookRepo;

    @Mock
    BookSourceLinkRepository linkRepo;

    @Mock
    ReadingRecordRepository recordRepo;

    @InjectMocks
    BookLinkService service;

    @BeforeEach
    void setUp() {
        lenient().when(bookRepo.findByIsbn13(any())).thenReturn(Optional.empty());
        lenient().when(bookRepo.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(recordRepo.findById(1L)).thenReturn(Optional.of(mock(ReadingRecord.class)));
    }

    private LinkBookRequest request(String source) {
        LinkBookRequest r = new LinkBookRequest();
        r.setSource(source);
        r.setExternalId("ext-1");
        r.setTitle("채식주의자");
        r.setAuthor("한강");
        r.setIsbn13("9788936433598");
        return r;
    }

    @Test
    @DisplayName("source가 LOCAL이면 동일 인스턴스가 아니어도(JSON 역직렬화 등) 소스 링크를 만들지 않는다")
    void linkRecord_skipsSourceLinkForLocal() {
        // 문자열 리터럴과 다른 인스턴스 — 예전 == 비교에서는 LOCAL로 인식되지 않았다
        String local = new String("LOCAL");

        service.linkRecord(1L, request(local));

        verifyNoInteractions(linkRepo);
    }

    @Test
    @DisplayName("외부 소스(NLK)면 소스 링크를 저장한다")
    void linkRecord_savesSourceLinkForExternal() {
        when(linkRepo.findBySourceAndExternalId("NLK", "ext-1")).thenReturn(Optional.empty());

        service.linkRecord(1L, request("NLK"));

        verify(linkRepo).save(any(BookSourceLink.class));
    }
}
