package com.slop.orot.domain.headhunt.service;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.headhunt.dto.OfferCounts;
import com.slop.orot.domain.headhunt.dto.OfferListRequest;
import com.slop.orot.domain.headhunt.dto.OfferSendRequest;
import com.slop.orot.domain.headhunt.dto.OfferSendResponse;
import com.slop.orot.domain.headhunt.dto.ReceivedOfferListResponse;
import com.slop.orot.domain.headhunt.dto.ReceivedOfferResponse;
import com.slop.orot.domain.headhunt.dto.SentOfferListResponse;
import com.slop.orot.domain.headhunt.dto.SentOfferResponse;
import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.entity.OfferStatus;
import com.slop.orot.domain.headhunt.repository.HeadhuntOfferRepository;
import com.slop.orot.domain.headhunt.repository.HeadhuntOfferRepository.OfferStatusCount;
import com.slop.orot.domain.headhunt.repository.HeadhuntSolutionRepository;
import com.slop.orot.domain.headhunt.support.ContactMasker;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HeadhuntOfferService {

    private static final int DEFAULT_PAGE_SIZE = 10;

    private final HeadhuntAccessChecker accessChecker;
    private final HeadhuntOfferRepository offerRepository;
    private final HeadhuntSolutionRepository solutionRepository;
    private final UserRepository userRepository;
    private final FieldRepository fieldRepository;
    private final ContactMasker contactMasker;

    /**
     * [HEAD-004] 인재에게 포지션을 제안한다. 같은 인재에게 여러 번 보낼 수 있다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 인재, 포지션 이름, 분야, 고용 형태, 근무지, 메시지
     * @return 답변 대기 상태로 저장한 제안과 답변 기한
     * @throws BusinessException 승인된 기업이 아니거나, 지금 볼 수 없는 인재이거나(TALENT_NOT_FOUND), 없는 분야일 때
     */
    @Transactional
    public OfferSendResponse send(Long memberId, OfferSendRequest request) {
        Company company = accessChecker.findApprovedCompany(memberId);

        // 번호만 바꿔 보내는 것을 막으려고, 인재 상세에서 볼 수 있는 사람인지 다시 확인한다
        if (solutionRepository.findVisible(request.userId()).isEmpty()) {
            throw new BusinessException(ErrorCode.TALENT_NOT_FOUND);
        }
        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> new BusinessException(ErrorCode.TALENT_NOT_FOUND));
        Field field = fieldRepository.findById(request.fieldId())
                .orElseThrow(() -> new BusinessException(ErrorCode.FIELD_NOT_FOUND));

        HeadhuntOffer offer = offerRepository.save(HeadhuntOffer.builder()
                .company(company)
                .user(user)
                .field(field)
                .positionName(request.positionName())
                .employmentType(request.employmentType())
                .location(request.location())
                .message(request.message())
                .now(LocalDateTime.now())
                .build());

        return OfferSendResponse.from(offer);
    }

    /**
     * [HEAD-005] 우리 기업이 보낸 제안을 최신순으로 한 페이지 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 상태, 페이지 번호와 크기, 비어 있으면 전체 0쪽 10개
     * @return 상태별 개수와 제안 목록. 이메일은 수락한 제안에만 있다
     * @throws BusinessException 승인된 기업이 아닐 때
     */
    // 개수와 목록을 따로 읽으므로 같은 시점의 값을 읽는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SentOfferListResponse getSentOffers(Long memberId, OfferListRequest request) {
        Long companyId = accessChecker.findApprovedCompany(memberId).getCompanyId();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireBefore = HeadhuntOffer.expireBefore(now);
        PageRequest pageable = toPageable(request);

        Page<HeadhuntOffer> offers = offerRepository.findSent(companyId, request.status(), expireBefore, pageable);

        return new SentOfferListResponse(
                toCounts(offerRepository.countSentByStatus(companyId, expireBefore)),
                offers.getContent().stream().map(offer -> toSentResponse(offer, now)).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                offers.getTotalElements(),
                offers.getTotalPages());
    }

    /**
     * [HEAD-009] 보낸 제안을 취소한다. 답변 대기 중일 때만 취소할 수 있다.
     *
     * @param memberId 로그인한 회원 ID
     * @param offerId 제안 ID
     * @param status CANCELED만 받는다
     * @return 취소한 제안
     * @throws BusinessException 승인된 기업이 아니거나, 다른 기업의 제안이거나, 이미 끝난 제안일 때
     */
    @Transactional
    public SentOfferResponse cancel(Long memberId, Long offerId, OfferStatus status) {
        if (status != OfferStatus.CANCELED) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Company company = accessChecker.findApprovedCompany(memberId);

        // 제안을 잠그고, 우리 기업이 보낸 답변 대기 중인 제안인지 확인
        HeadhuntOffer offer = lockOffer(offerId);
        if (!offer.getCompany().getCompanyId().equals(company.getCompanyId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        LocalDateTime now = LocalDateTime.now();
        validatePending(offer, now);

        offer.cancel(now);
        return toSentResponse(offer, now);
    }

    /**
     * [HEAD-005] 내가 받은 제안을 최신순으로 한 페이지 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 상태, 페이지 번호와 크기, 비어 있으면 전체 0쪽 10개
     * @return 상태별 개수와 제안 목록
     * @throws BusinessException 구직자가 아니거나 활성 상태가 아닐 때
     */
    // 개수와 목록을 따로 읽으므로 같은 시점의 값을 읽는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReceivedOfferListResponse getReceivedOffers(Long memberId, OfferListRequest request) {
        Long userId = accessChecker.findActiveUser(memberId).getUserId();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireBefore = HeadhuntOffer.expireBefore(now);
        PageRequest pageable = toPageable(request);

        Page<HeadhuntOffer> offers = offerRepository.findReceived(userId, request.status(), expireBefore, pageable);

        return new ReceivedOfferListResponse(
                toCounts(offerRepository.countByStatus(userId, expireBefore)),
                offers.getContent().stream().map(offer -> ReceivedOfferResponse.of(offer, now)).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                offers.getTotalElements(),
                offers.getTotalPages());
    }

    /**
     * [HEAD-005] 받은 제안 한 건을 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param offerId 제안 ID
     * @return 기업, 포지션, 메시지, 답변 기한이 담긴 제안
     * @throws BusinessException 없는 제안이거나 다른 사람이 받은 제안일 때
     */
    @Transactional(readOnly = true)
    public ReceivedOfferResponse getReceivedOffer(Long memberId, Long offerId) {
        User user = accessChecker.findActiveUser(memberId);
        HeadhuntOffer offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.HEADHUNT_OFFER_NOT_FOUND));
        validateReceiver(offer, user);

        return ReceivedOfferResponse.of(offer, LocalDateTime.now());
    }

    /**
     * [HEAD-010] 받은 제안을 수락하거나 거절한다. 답한 뒤에는 바꿀 수 없다.
     * 수락하면 지금의 이메일을 제안에 저장하고, 제안한 기업만 그 이메일을 볼 수 있다.
     *
     * @param memberId 로그인한 회원 ID
     * @param offerId 제안 ID
     * @param status ACCEPTED나 REJECTED만 받는다
     * @return 답한 제안
     * @throws BusinessException 다른 사람이 받은 제안이거나, 이미 끝난 제안이거나,
     *                           제안한 기업이 활동하지 않는데 수락할 때(HEADHUNT_OFFER_UNAVAILABLE)
     */
    @Transactional
    public ReceivedOfferResponse answer(Long memberId, Long offerId, OfferStatus status) {
        if (status != OfferStatus.ACCEPTED && status != OfferStatus.REJECTED) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        User user = accessChecker.findActiveUser(memberId);

        // 제안을 잠그고, 내가 받은 답변 대기 중인 제안인지 확인
        HeadhuntOffer offer = lockOffer(offerId);
        validateReceiver(offer, user);
        LocalDateTime now = LocalDateTime.now();
        validatePending(offer, now);

        if (status == OfferStatus.REJECTED) {
            offer.reject(now);
            return ReceivedOfferResponse.of(offer, now);
        }

        // 활동하지 않는 기업에는 이메일을 넘기지 않는다
        if (offer.getCompany().getMember().getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.HEADHUNT_OFFER_UNAVAILABLE);
        }
        offer.accept(user.getMember().getEmail(), now);
        return ReceivedOfferResponse.of(offer, now);
    }

    private HeadhuntOffer lockOffer(Long offerId) {
        return offerRepository.findByIdForUpdate(offerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.HEADHUNT_OFFER_NOT_FOUND));
    }

    private void validateReceiver(HeadhuntOffer offer, User user) {
        if (!offer.getUser().getUserId().equals(user.getUserId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }

    // 만료와 이미 처리된 제안은 화면의 안내가 달라 오류를 나눈다.
    private void validatePending(HeadhuntOffer offer, LocalDateTime now) {
        switch (offer.statusAt(now)) {
            case PENDING -> { }
            case EXPIRED -> throw new BusinessException(ErrorCode.HEADHUNT_OFFER_EXPIRED);
            case ACCEPTED, REJECTED, CANCELED -> throw new BusinessException(ErrorCode.ALREADY_PROCESSED);
        }
    }

    // 닉네임에 연락처를 적어 둔 사람이 있을 수 있어 가려서 보여 준다.
    private SentOfferResponse toSentResponse(HeadhuntOffer offer, LocalDateTime now) {
        return SentOfferResponse.of(offer, contactMasker.mask(offer.getUser().getNickname()), now);
    }

    private OfferCounts toCounts(List<OfferStatusCount> counts) {
        return OfferCounts.from(counts.stream()
                .collect(Collectors.toMap(OfferStatusCount::getStatus, OfferStatusCount::getCount)));
    }

    private PageRequest toPageable(OfferListRequest request) {
        return PageRequest.of(
                request.page() == null ? 0 : request.page(),
                request.size() == null ? DEFAULT_PAGE_SIZE : request.size());
    }
}
