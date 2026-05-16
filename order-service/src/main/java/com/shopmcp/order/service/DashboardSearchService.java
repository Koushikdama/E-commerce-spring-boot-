package com.shopmcp.order.service;

import com.shopmcp.order.client.UserClient;
import com.shopmcp.order.client.VendorClient;
import com.shopmcp.order.client.dto.UserSearchDto;
import com.shopmcp.order.client.dto.VendorSearchDto;
import com.shopmcp.order.dto.request.DashboardSearchFilters;
import com.shopmcp.order.dto.request.DashboardSearchRequest;
import com.shopmcp.order.dto.response.PageResponse;
import com.shopmcp.order.entity.OrderStatus;
import com.shopmcp.order.exception.ErrorCode;
import com.shopmcp.order.exception.ShopException;
import com.shopmcp.order.exception.ValidationException;
import com.shopmcp.order.security.AccessScope;
import com.shopmcp.order.security.CurrentUser;
import com.shopmcp.order.web.EnumSelection;
import com.shopmcp.order.web.PageQuery;
import com.shopmcp.order.web.Paging;
import com.shopmcp.order.web.SortQuery;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class DashboardSearchService {

    private static final List<String> USER_STATUSES = List.of("ACTIVE", "DISABLED");
    private static final List<String> VENDOR_STATUSES = List.of("PENDING", "APPROVED", "REJECTED", "SUSPENDED");
    private static final List<String> ORDER_STATUSES = Arrays.stream(OrderStatus.values()).map(Enum::name).toList();
    private static final String STATUS = "filters.status";
    private static final String TO = "filters.createdTo";

    private final OrderQueryService orderQueryService;
    private final UserClient userClient;
    private final VendorClient vendorClient;
    private final Paging paging;

    public DashboardSearchService(OrderQueryService orderQueryService, UserClient userClient,
                                  VendorClient vendorClient,
                                  Paging paging) {
        this.orderQueryService = orderQueryService;
        this.userClient = userClient;
        this.vendorClient = vendorClient;
        this.paging = paging;
    }

    public Mono<PageResponse<Object>> search(CurrentUser user, DashboardSearchRequest request) {
        return Mono.defer(() -> {
            PageQuery page = paging.of(request.page(), request.size());
            requireOrdered(request.filters());
            return switch (request.type()) {
                case ORDERS -> orders(user, request, page);
                case USERS -> users(user, request, page);
                case VENDORS -> vendors(user, request, page);
            };
        });
    }

    private Mono<PageResponse<Object>> orders(CurrentUser user, DashboardSearchRequest request, PageQuery page) {
        requireScope(user, AccessScope.ORDERS);
        DashboardSearchFilters filters = request.filters();
        rejectIfPresent("phrase", filters.phrase(), request);
        rejectIfPresent("role", filters.role(), request);
        requireStatus(filters.status(), ORDER_STATUSES);
        List<OrderStatus> status = EnumSelection.of(filters.status().stream().map(OrderStatus::valueOf).toList());
        SortQuery sort = SortQuery.of(request.sort(), OrderQueryService.SORT_FIELDS, OrderQueryService.DEFAULT_SORT);
        return orderQueryService.search(new OrderFilter(status, filters.userId(), filters.vendorId(),
                filters.createdFrom(), filters.createdTo()), page, sort).map(DashboardSearchService::untyped);
    }

    private Mono<PageResponse<Object>> users(CurrentUser user, DashboardSearchRequest request, PageQuery page) {
        requireScope(user, AccessScope.USERS);
        DashboardSearchFilters filters = request.filters();
        rejectIfPresent("userId", filters.userId(), request);
        rejectIfPresent("vendorId", filters.vendorId(), request);
        requireStatus(filters.status(), USER_STATUSES);
        return userClient.search(new UserSearchDto(page.page(), page.size(), request.sort(),
                new UserSearchDto.Filters(filters.phrase(), filters.status(), filters.role(), filters.createdFrom(),
                        filters.createdTo()))).map(DashboardSearchService::untyped);
    }

    private Mono<PageResponse<Object>> vendors(CurrentUser user, DashboardSearchRequest request, PageQuery page) {
        requireScope(user, AccessScope.VENDORS);
        DashboardSearchFilters filters = request.filters();
        rejectIfPresent("role", filters.role(), request);
        rejectIfPresent("userId", filters.userId(), request);
        rejectIfPresent("vendorId", filters.vendorId(), request);
        requireStatus(filters.status(), VENDOR_STATUSES);
        return vendorClient.search(new VendorSearchDto(page.page(), page.size(), request.sort(),
                new VendorSearchDto.Filters(filters.phrase(), filters.status(), filters.createdFrom(),
                        filters.createdTo()))).map(DashboardSearchService::untyped);
    }

    private static <T> PageResponse<Object> untyped(PageResponse<T> page) {
        return page.map(item -> (Object) item);
    }

    private static void requireScope(CurrentUser user, AccessScope scope) {
        if (!user.hasScope(scope)) {
            throw new ShopException(ErrorCode.FORBIDDEN, "You do not have access to this search.");
        }
    }

    private static void requireStatus(List<String> status, List<String> allowed) {
        if (!allowed.containsAll(status)) {
            throw new ValidationException(STATUS, "must be one of " + allowed, status);
        }
    }

    private static void requireOrdered(DashboardSearchFilters filters) {
        if (filters.createdFrom() != null && filters.createdTo() != null
                && !filters.createdFrom().isBefore(filters.createdTo())) {
            throw new ValidationException(TO, "must be after createdFrom", filters.createdTo());
        }
    }

    private static void rejectIfPresent(String filter, Object value, DashboardSearchRequest request) {
        if (value != null) {
            throw new ValidationException("filters." + filter, "cannot be used when type is " + request.type(), value);
        }
    }
}
