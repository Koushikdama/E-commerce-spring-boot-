package com.shopmcp.inventory.dto.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shopmcp.inventory.dto.request.SortDirection;
import com.shopmcp.inventory.dto.request.SortRequest;
import com.shopmcp.inventory.exception.ValidationException;
import com.shopmcp.inventory.config.PagingProperties;
import com.shopmcp.inventory.web.PageQuery;
import com.shopmcp.inventory.web.Paging;
import com.shopmcp.inventory.web.SortQuery;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PageResponseTest {

    @Test
    void computesPageMetadata() {
        PageResponse<String> page = PageResponse.of(List.of("a", "b"), 0, 20, 134);

        assertThat(page.totalPages()).isEqualTo(7);
        assertThat(page.first()).isTrue();
        assertThat(page.last()).isFalse();
    }

    @Test
    void emptyResultIsFirstAndLast() {
        PageResponse<String> page = PageResponse.of(List.of(), 0, 20, 0);

        assertThat(page.totalPages()).isZero();
        assertThat(page.first()).isTrue();
        assertThat(page.last()).isTrue();
    }

    @Test
    void pagingAppliesTheConfiguredDefaultAndMaximum() {
        Paging paging = new Paging(new PagingProperties(20, 100));

        assertThatThrownBy(() -> paging.of(0, 101)).isInstanceOf(ValidationException.class)
                .hasMessageContaining("must be between 1 and 100");
        assertThatThrownBy(() -> paging.of(0, 0)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> paging.of(-1, 20)).isInstanceOf(ValidationException.class);
        assertThat(paging.of(null, null)).isEqualTo(new PageQuery(0, 20));
        assertThat(paging.of(0, 100)).isEqualTo(new PageQuery(0, 100));
        assertThat(new PageQuery(2, 10).offset()).isEqualTo(20);
    }

    @Test
    void sortQueryAllowsOnlyListedFields() {
        SortQuery fallback = new SortQuery("createdAt", true);

        assertThat(SortQuery.of(List.of(), Set.of("createdAt"), fallback)).isEqualTo(fallback);
        assertThat(SortQuery.of(sort("price", SortDirection.ASC), Set.of("price"), fallback))
                .isEqualTo(new SortQuery("price", false));
        assertThatThrownBy(() -> SortQuery.of(sort("password", SortDirection.DESC), Set.of("price"), fallback))
                .isInstanceOf(ValidationException.class);
    }

    private static List<SortRequest> sort(String field, SortDirection direction) {
        return List.of(new SortRequest(field, direction));
    }
}
