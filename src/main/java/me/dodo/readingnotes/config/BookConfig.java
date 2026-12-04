package me.dodo.readingnotes.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.client.RestClient;

import java.util.List;

@Configuration
public class BookConfig {

    @Value("${external.yes24.book.base-url}")
    private String yes24BaseUrl;

    @Value("${external.nlk.book.base-url}")
    private String nlkBaseUrl;

    @Value("${external.nlk.book.cert-key}")
    private String nlkCertKey;

    private ClientHttpRequestFactory requestFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        return factory;
    }

    // YES24 API 키는 Yes24BookClient 가 요청마다 X-Api-Key 헤더로 붙인다.
    // 키가 비어있어도 기동은 되도록 여기서는 검증하지 않는다(Yes24BookClient 가 호출을 건너뜀).
    @Bean(name = "yes24BookRestClient")
    public RestClient yes24BookRestClient() {
        return RestClient.builder()
                .requestFactory(requestFactory())
                .baseUrl(yes24BaseUrl)
                .build();
    }

    // JSON 응답인데 Content-Type 이 application/json 이 아닌 외부 API 대응용
    private static List<MediaType> lenientJsonMediaTypes() {
        return List.of(
                MediaType.APPLICATION_JSON,
                MediaType.valueOf("text/javascript"),
                MediaType.valueOf("application/javascript"),
                MediaType.valueOf("application/x-javascript"),
                MediaType.TEXT_PLAIN,
                MediaType.TEXT_HTML
        );
    }

    @Bean(name = "nlkBookRestClient")
    public RestClient nlkBookRestClient() {
        if (nlkCertKey == null || nlkCertKey.isBlank()) {
            throw new IllegalStateException("국립중앙도서관(SEOJI) 인증키가 비어있습니다.");
        }
        // SEOJI result_style=json 응답은 Content-Type이 application/json이 아닐 수 있어(text/plain 등)
        // Jackson 컨버터가 해당 미디어타입도 JSON으로 역직렬화하도록 확장한다.
        MappingJackson2HttpMessageConverter jacksonConverter = new MappingJackson2HttpMessageConverter();
        jacksonConverter.setSupportedMediaTypes(lenientJsonMediaTypes());
        return RestClient.builder()
                .requestFactory(requestFactory())
                .baseUrl(nlkBaseUrl)
                .messageConverters(converters -> {
                    converters.removeIf(c -> c instanceof MappingJackson2HttpMessageConverter);
                    converters.add(jacksonConverter);
                })
                .build();
    }
}
