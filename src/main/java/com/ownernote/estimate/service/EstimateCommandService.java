package com.ownernote.estimate.service;

import com.ownernote.business.domain.BankCode;
import com.ownernote.business.domain.Business;
import com.ownernote.business.exception.BusinessErrorCode;
import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.catalog.repository.CatalogItemRepository;
import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.customer.repository.CustomerRepository;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.ShareToken;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.controller.dto.CreateDealRequest;
import com.ownernote.estimate.controller.dto.EstimateCustomerRequest;
import com.ownernote.estimate.controller.dto.EstimateItemRequest;
import com.ownernote.estimate.controller.dto.EstimateSendResponse;
import com.ownernote.estimate.controller.dto.SupplierSnapshot;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateAmounts;
import com.ownernote.estimate.domain.EstimateItem;
import com.ownernote.estimate.domain.EstimateNumber;
import com.ownernote.estimate.domain.EstimateSendHistory;
import com.ownernote.estimate.domain.Supplier;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.estimate.repository.EstimateSendHistoryRepository;
import com.ownernote.global.domain.Money;
import com.ownernote.global.http.IdempotencyKey;
import com.ownernote.global.http.ShareUrlFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

@Service
@RequiredArgsConstructor
@Transactional
public class EstimateCommandService {

    private final BusinessRepository businessRepository;
    private final CustomerRepository customerRepository;
    private final CatalogItemRepository catalogItemRepository;
    private final DealRepository dealRepository;
    private final EstimateRepository estimateRepository;
    private final EstimateSendHistoryRepository estimateSendHistoryRepository;
    private final ShareUrlFactory shareUrlFactory;
    private final Clock clock;

    /**
     * 거래, 견적서, 첫 발송 기록을 한 번에 저장한다. 같은 키로 다시 요청하면 새로 만들지 않고 처음 결과를 돌려준다.
     */
    public EstimateSendResponse createDeal(Long memberId, IdempotencyKey idempotencyKey, CreateDealRequest request) {
        // 사업장을 잠가 같은 키의 동시 요청이 거래를 두 번 만들거나 견적번호가 겹치지 않게 한다.
        Business business = businessRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(BusinessErrorCode.BUSINESS_REQUIRED));

        Optional<Deal> existingDeal = dealRepository.findByBusinessIdAndIdempotencyKey(
                business.getBusinessId(), idempotencyKey.value());
        if (existingDeal.isPresent()) {
            return firstSendResponse(existingDeal.get());
        }

        return createAndSend(business, idempotencyKey, request);
    }

    private EstimateSendResponse createAndSend(
            Business business,
            IdempotencyKey idempotencyKey,
            CreateDealRequest request
    ) {
        Long businessId = business.getBusinessId();
        Supplier supplier = request.supplier() == null ? Supplier.from(business) : toSupplier(request.supplier());
        Long customerId = findCustomerId(businessId, request.customer());
        List<EstimateItem> items = toItems(businessId, request.items());
        Money customDepositAmount = request.depositAmount() == null ? null : new Money(request.depositAmount());
        EstimateAmounts amounts = EstimateAmounts.calculate(items, request.depositType(), customDepositAmount);

        // 다시 요청했을 때도 같은 시각을 돌려주도록 DB가 저장하는 단위에 맞춘다.
        LocalDateTime sendRequestedAt = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
        Deal deal = dealRepository.save(Deal.create(
                businessId,
                customerId,
                request.title(),
                request.workScheduledDate(),
                request.paymentDueDate(),
                ShareToken.generate().value(),
                idempotencyKey.value(),
                sendRequestedAt));
        Estimate estimate = estimateRepository.save(toEstimate(
                deal, nextEstimateNumber(businessId, sendRequestedAt.toLocalDate()), request, supplier, items, amounts));
        EstimateSendHistory sendHistory = estimateSendHistoryRepository.save(EstimateSendHistory.create(
                estimate.getEstimateId(), request.channel(), request.message(), sendRequestedAt));

        return toResponse(deal, estimate, sendHistory);
    }

    private EstimateSendResponse firstSendResponse(Deal deal) {
        Estimate estimate = estimateRepository.findFirstByDealIdOrderByEstimateId(deal.getDealId())
                .orElseThrow(() -> new IllegalStateException("거래에 견적서가 없습니다. dealId=" + deal.getDealId()));
        EstimateSendHistory sendHistory = estimateSendHistoryRepository
                .findFirstByEstimateIdOrderByEstimateSendHistoryId(estimate.getEstimateId())
                .orElseThrow(() -> new IllegalStateException(
                        "견적서에 발송 기록이 없습니다. estimateId=" + estimate.getEstimateId()));

        return toResponse(deal, estimate, sendHistory);
    }

    private EstimateSendResponse toResponse(Deal deal, Estimate estimate, EstimateSendHistory sendHistory) {
        return EstimateSendResponse.of(
                deal, estimate, sendHistory, shareUrlFactory.create(deal.getShareToken()), clock.getZone());
    }

    private EstimateNumber nextEstimateNumber(Long businessId, LocalDate date) {
        return estimateRepository.findLastEstimateNumber(businessId, EstimateNumber.prefixOf(date))
                .map(lastNumber -> EstimateNumber.next(date, lastNumber))
                .orElseGet(() -> EstimateNumber.first(date));
    }

    private Estimate toEstimate(
            Deal deal,
            EstimateNumber estimateNumber,
            CreateDealRequest request,
            Supplier supplier,
            List<EstimateItem> items,
            EstimateAmounts amounts
    ) {
        Estimate.EstimateBuilder builder = Estimate.builder()
                .dealId(deal.getDealId())
                .estimateNumber(estimateNumber.value())
                .title(request.title())
                .supplierName(supplier.name())
                .supplierPhone(supplier.phone())
                .supplierRegistrationNumber(supplier.registrationNumber())
                .supplierRepresentativeName(supplier.representativeName())
                .supplierBusinessAddress(supplier.businessAddress())
                .supplierBusinessType(supplier.businessType())
                .supplierBusinessCategory(supplier.businessCategory())
                .bank(supplier.bank())
                .accountNumber(supplier.accountNumber())
                .accountHolder(supplier.accountHolder())
                .workAddress(request.workAddress())
                .scheduledDate(request.workScheduledDate())
                .supplyAmount(amounts.supplyAmount())
                .vatAmount(amounts.vatAmount())
                .totalAmount(amounts.totalAmount())
                .depositType(request.depositType())
                .depositAmount(amounts.depositAmount())
                .paymentDueDate(request.paymentDueDate())
                .message(request.customerNote())
                .items(items);

        EstimateCustomerRequest customer = request.customer();
        if (customer != null) {
            builder.customerName(customer.name())
                    .customerPhone(customer.phone())
                    .customerType(customer.customerType())
                    .customerCompanyName(customer.companyName())
                    .customerRegistrationNumber(customer.registrationNumber());
        }
        return builder.build();
    }

    private Supplier toSupplier(SupplierSnapshot supplier) {
        BankCode bank = BankCode.findByDisplayName(supplier.bank())
                .orElseThrow(() -> invalidValue("supplier.bank"));

        return new Supplier(
                supplier.displayName(),
                supplier.representativeName(),
                supplier.address(),
                supplier.phone(),
                bank,
                supplier.accountNumber(),
                supplier.accountHolder(),
                supplier.registrationNumber(),
                supplier.businessType(),
                supplier.businessItem());
    }

    private Long findCustomerId(Long businessId, EstimateCustomerRequest customer) {
        if (customer == null) {
            return null;
        }
        return findOwnedId(
                customer.customerId(), businessId,
                customerRepository::existsByCustomerIdAndBusinessId, "customer.customerId");
    }

    private List<EstimateItem> toItems(Long businessId, List<EstimateItemRequest> requests) {
        List<EstimateItem> items = new ArrayList<>();
        for (EstimateItemRequest request : requests) {
            Long catalogItemId = findOwnedId(
                    request.catalogItemId(), businessId,
                    catalogItemRepository::existsByCatalogItemIdAndBusinessId,
                    "items[%d].catalogItemId".formatted(items.size()));
            items.add(EstimateItem.create(
                    catalogItemId,
                    request.name(),
                    request.quantity(),
                    request.unit(),
                    new Money(request.unitPrice()),
                    request.vatType(),
                    items.size() + 1));
        }
        return items;
    }

    /** 요청에 담긴 ID가 이 사업장의 것인지 확인한다. 생략했으면 null을 돌려준다. */
    private Long findOwnedId(String id, Long businessId, BiPredicate<Long, Long> existsInBusiness, String field) {
        if (id == null) {
            return null;
        }

        Long parsedId;
        try {
            parsedId = Long.valueOf(id);
        } catch (NumberFormatException exception) {
            throw invalidValue(field);
        }
        if (!existsInBusiness.test(parsedId, businessId)) {
            throw invalidValue(field);
        }
        return parsedId;
    }

    private BusinessException invalidValue(String field) {
        return new BusinessException(
                CommonErrorCode.VALIDATION_FAILED, List.of(new FieldError(field, FieldErrorCode.INVALID_VALUE)));
    }
}
