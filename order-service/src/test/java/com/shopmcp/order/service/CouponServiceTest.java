package com.shopmcp.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shopmcp.order.dto.request.CouponRequest;
import com.shopmcp.order.entity.CouponType;
import com.shopmcp.order.exception.FieldViolation;
import com.shopmcp.order.exception.ProblemProperties;
import com.shopmcp.order.exception.ValidationException;
import com.shopmcp.order.mapper.CouponMapper;
import com.shopmcp.order.repository.CouponRepository;
import com.shopmcp.order.support.TestData;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

class CouponServiceTest {

    private final CouponRepository repository = mock(CouponRepository.class);
    private final CouponService service = new CouponService(repository, new CouponMapper(), TestData.CLOCK,
            TestData.orderProperties());

    @Test
    void valuesAboveTheConfiguredLimitsAreRejectedOnCreateAndUpdate() {
        CouponRequest request = request(CouponType.PERCENT, "100.01", 1_000_001, 1_001);

        assertThat(rejectedFields(service.create(TestData.staff(), request)))
                .containsExactly("value", "usageLimit", "perUserLimit");
        assertThat(rejectedFields(service.update("SAVE10", request)))
                .containsExactly("value", "usageLimit", "perUserLimit");
        verifyNoInteractions(repository);
    }

    @Test
    void valuesAtTheLimitAreAcceptedAndPerUserLimitHasADefault() {
        when(repository.insert(any())).thenReturn(Mono.just(true));

        assertThat(service.create(TestData.staff(), request(CouponType.PERCENT, "100", 1_000_000, 1_000)).block()
                .perUserLimit()).isEqualTo(1_000);
        assertThat(service.create(TestData.staff(), request(CouponType.FIXED, "500", null, null)).block()
                .perUserLimit()).isEqualTo(1);
    }

    @Test
    void unknownCouponStillAnswersNotFoundOnUpdate() {
        when(repository.updateRules(eq("SAVE10"), any())).thenReturn(Mono.empty());

        assertThat(service.update("save10", request(CouponType.FIXED, "5", null, null))
                .map(updated -> "").onErrorResume(error -> Mono.just(error.getClass().getSimpleName())).block())
                .isEqualTo("CouponNotFoundException");
    }

    @SuppressWarnings("unchecked")
    private static List<String> rejectedFields(Mono<?> call) {
        ValidationException error = catchThrowableOfType(ValidationException.class, call::block);
        return ((List<FieldViolation>) error.getProperties().get(ProblemProperties.ERRORS)).stream()
                .map(FieldViolation::field)
                .toList();
    }

    private static CouponRequest request(CouponType type, String value, Integer usageLimit, Integer perUserLimit) {
        return new CouponRequest("SAVE10", null, type, new BigDecimal(value), null, null, null,
                TestData.NOW.plusSeconds(3600), usageLimit, perUserLimit, true);
    }
}
