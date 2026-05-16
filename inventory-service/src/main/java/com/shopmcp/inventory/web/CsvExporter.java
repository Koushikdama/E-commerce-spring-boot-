package com.shopmcp.inventory.web;

import com.shopmcp.inventory.config.ExportProperties;
import com.shopmcp.inventory.dto.response.PageResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class CsvExporter {

    public static final String TEXT_CSV_VALUE = "text/csv";
    public static final String TRUNCATED_HEADER = "X-Export-Truncated";
    public static final String DESCRIPTION = " Takes the body of the matching search; page and size are ignored. "
            + "Returns a CSV file with at most the configured number of rows; the header X-Export-Truncated "
            + "is true when more rows matched.";
    private static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ExportProperties properties;
    private final Clock clock;

    public CsvExporter(ExportProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public <T> Mono<ResponseEntity<String>> export(String name, CsvTable<T> table,
                                                   Function<PageQuery, Mono<PageResponse<T>>> fetch) {
        return Flux.range(0, properties.maxPages())
                .concatMap(page -> fetch.apply(new PageQuery(page, properties.pageSize())))
                .takeUntil(PageResponse::last)
                .collectList()
                .map(pages -> response(name, table, pages));
    }

    private <T> ResponseEntity<String> response(String name, CsvTable<T> table, List<PageResponse<T>> pages) {
        List<T> rows = pages.stream()
                .flatMap(page -> page.content().stream())
                .limit(properties.maxRows())
                .toList();
        boolean truncated = !pages.getLast().last() || pages.getLast().totalElements() > rows.size();
        String fileName = name + "-" + LocalDate.now(clock) + ".csv";
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .header(TRUNCATED_HEADER, String.valueOf(truncated))
                .body(table.write(rows));
    }
}
