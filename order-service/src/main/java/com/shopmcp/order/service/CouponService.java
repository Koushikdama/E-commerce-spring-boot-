package com.shopmcp.order.service;

import com.shopmcp.order.config.OrderProperties;
import com.shopmcp.order.dto.request.CouponRequest;
import com.shopmcp.order.dto.response.CouponResponse;
import com.shopmcp.order.dto.response.PageResponse;
import com.shopmcp.order.entity.Coupon;
import com.shopmcp.order.entity.CouponRejection;
import com.shopmcp.order.entity.CouponType;
import com.shopmcp.order.exception.CouponAlreadyExistsException;
import com.shopmcp.order.exception.CouponNotApplicableException;
import com.shopmcp.order.exception.CouponNotFoundException;
import com.shopmcp.order.exception.FieldViolation;
import com.shopmcp.order.exception.ValidationException;
import com.shopmcp.order.mapper.CouponMapper;
import com.shopmcp.order.repository.CouponRepository;
import com.shopmcp.order.security.CurrentUser;
import com.shopmcp.order.web.PageQuery;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class CouponService {

    private static final String CODE = "code";
    private static final String VALUE = "value";
    private static final String USAGE_LIMIT = "usageLimit";
    private static final String PER_USER_LIMIT = "perUserLimit";
    private static final String AT_MOST = "must be less than or equal to ";
    private static final String PERCENT_AT_MOST = "must not exceed %s for a PERCENT coupon";

    private final CouponRepository repository;
    private final CouponMapper mapper;
    private final Clock clock;
    private final OrderProperties.Coupons properties;

    public CouponService(CouponRepository repository, CouponMapper mapper, Clock clock,
                         OrderProperties properties) {
        this.repository = repository;
        this.mapper = mapper;
        this.clock = clock;
        this.properties = properties.coupons();
    }

    public Mono<CouponResponse> create(CurrentUser manager, CouponRequest request) {
        return Mono.defer(() -> {
            if (request.code() == null) {
                throw new ValidationException(CODE, "must not be blank", null);
            }
            Coupon coupon = mapper.toCoupon(normalize(request.code()), checked(request), null, manager.userId(),
                    clock.instant());
            return repository.insert(coupon)
                    .filter(inserted -> inserted)
                    .switchIfEmpty(Mono.error(() -> new CouponAlreadyExistsException(coupon.code())))
                    .thenReturn(mapper.toResponse(coupon));
        });
    }

    public Mono<CouponResponse> update(String code, CouponRequest request) {
        String normalized = normalize(code);
        if (request.code() != null && !normalize(request.code()).equals(normalized)) {
            return Mono.error(new ValidationException(CODE, "cannot be changed", request.code()));
        }
        return Mono.fromSupplier(() -> checked(request))
                .flatMap(rules -> repository.updateRules(normalized, existing -> mapper.toCoupon(normalized, rules,
                        existing, existing.createdBy(), clock.instant())))
                .switchIfEmpty(Mono.error(() -> new CouponNotFoundException(normalized)))
                .map(mapper::toResponse);
    }

    public Mono<CouponResponse> get(String code) {
        String normalized = normalize(code);
        return repository.findByCode(normalized)
                .switchIfEmpty(Mono.error(() -> new CouponNotFoundException(normalized)))
                .map(mapper::toResponse);
    }

    public Mono<PageResponse<CouponResponse>> list(Boolean active, PageQuery page) {
        return Mono.zip(repository.search(active, page).map(mapper::toResponse).collectList(),
                        repository.count(active))
                .map(parts -> PageResponse.of(parts.getT1(), page, parts.getT2()));
    }

    public Mono<Optional<AppliedCoupon>> find(String userId, String code) {
        if (code == null || code.isBlank()) {
            return Mono.just(Optional.empty());
        }
        String normalized = normalize(code);
        return Mono.zip(repository.findByCode(normalized)
                                .switchIfEmpty(Mono.error(() -> new CouponNotApplicableException(
                                        CouponRejection.UNKNOWN))),
                        repository.countUses(normalized, userId))
                .map(parts -> Optional.of(new AppliedCoupon(parts.getT1(), parts.getT2(),
                        properties.lowestPayable())));
    }

    private CouponRequest checked(CouponRequest request) {
        List<FieldViolation> violations = new ArrayList<>();
        if (request.type() == CouponType.PERCENT && request.value().compareTo(properties.maxPercent()) > 0) {
            violations.add(new FieldViolation(VALUE,
                    PERCENT_AT_MOST.formatted(properties.maxPercent().stripTrailingZeros().toPlainString()),
                    request.value()));
        }
        if (request.usageLimit() != null && request.usageLimit() > properties.maxUsageLimit()) {
            violations.add(new FieldViolation(USAGE_LIMIT, AT_MOST + properties.maxUsageLimit(),
                    request.usageLimit()));
        }
        if (request.perUserLimit() != null && request.perUserLimit() > properties.maxPerUserLimit()) {
            violations.add(new FieldViolation(PER_USER_LIMIT, AT_MOST + properties.maxPerUserLimit(),
                    request.perUserLimit()));
        }
        if (!violations.isEmpty()) {
            throw new ValidationException(violations.getFirst().message(), violations);
        }
        return request.withPerUserLimit(request.perUserLimit() == null
                ? properties.defaultPerUserLimit()
                : request.perUserLimit());
    }

    private static String normalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
