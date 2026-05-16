package com.shopmcp.order.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shopmcp.order.config.ExportProperties;
import com.shopmcp.order.dto.response.PageResponse;
import com.shopmcp.order.support.TestData;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Mono;

class CsvExportTest {

    private record Row(String name, BigDecimal amount) {
    }

    private static final CsvTable<Row> TABLE = CsvTable.<Row>create()
            .column("name", Row::name)
            .column("amount", Row::amount);

    @Test
    void cellsAreQuotedAndFormulasAreDefused() {
        String csv = TABLE.write(List.of(new Row("Plain", new BigDecimal("-5.00")),
                new Row("Says \"hi\", twice", null), new Row("=SUM(A1)", BigDecimal.ONE),
                new Row("@cmd", BigDecimal.ONE), new Row("two\nlines", BigDecimal.ONE)));

        assertThat(csv).isEqualTo("name,amount\r\nPlain,-5.00\r\n\"Says \"\"hi\"\", twice\",\r\n"
                + "'=SUM(A1),1\r\n'@cmd,1\r\n\"two\nlines\",1\r\n");
    }

    @Test
    void pagesAreReadUntilTheLastOne() {
        List<Integer> asked = new ArrayList<>();
        CsvExporter exporter = new CsvExporter(new ExportProperties(10, 2), TestData.CLOCK);

        ResponseEntity<String> response = exporter.export("rows", TABLE, page -> {
            asked.add(page.page());
            return Mono.just(PageResponse.of(rows(page.page() == 2 ? 1 : 2), page, 5));
        }).block();

        assertThat(asked).containsExactly(0, 1, 2);
        assertThat(response.getBody().lines()).hasSize(6);
        assertThat(response.getHeaders().getFirst(CsvExporter.TRUNCATED_HEADER)).isEqualTo("false");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE)).startsWith("text/csv");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("attachment").contains("rows-2026-10-14.csv");
    }

    @Test
    void rowsBeyondTheLimitAreCutAndReported() {
        CsvExporter exporter = new CsvExporter(new ExportProperties(3, 2), TestData.CLOCK);

        ResponseEntity<String> response = exporter.export("rows", TABLE,
                page -> Mono.just(PageResponse.of(rows(2), page, 9))).block();

        assertThat(response.getBody().lines()).hasSize(4);
        assertThat(response.getHeaders().getFirst(CsvExporter.TRUNCATED_HEADER)).isEqualTo("true");
    }

    @Test
    void anEmptyResultIsOnlyTheHeaderLine() {
        CsvExporter exporter = new CsvExporter(new ExportProperties(3, 2), TestData.CLOCK);

        ResponseEntity<String> response = exporter.export("rows", TABLE,
                page -> Mono.just(PageResponse.of(List.<Row>of(), page, 0))).block();

        assertThat(response.getBody()).isEqualTo("name,amount\r\n");
        assertThat(response.getHeaders().getFirst(CsvExporter.TRUNCATED_HEADER)).isEqualTo("false");
    }

    private static List<Row> rows(int count) {
        return IntStream.range(0, count).mapToObj(index -> new Row("row", BigDecimal.TEN)).toList();
    }
}
