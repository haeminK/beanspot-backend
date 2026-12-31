package com.beanSpot.WEB3_4_Poten_BE.domain.cafe.service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.beanSpot.WEB3_4_Poten_BE.domain.admin.dto.res.AdminCafeListRes;
import com.beanSpot.WEB3_4_Poten_BE.domain.application.entity.Application;
import com.beanSpot.WEB3_4_Poten_BE.domain.application.entity.Status;
import com.beanSpot.WEB3_4_Poten_BE.domain.application.repository.ApplicationRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.dto.req.CafeCreateReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.dto.req.CafeUpdateReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.dto.res.CafeApplicationRes;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.dto.res.CafeDetailRes;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.dto.res.CafeInfoRes;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.entity.Cafe;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.exception.CafeNotFoundException;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.repository.CafeRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.member.entity.Member;
import com.beanSpot.WEB3_4_Poten_BE.domain.member.repository.MemberRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.review.repository.ReviewRepository;
import com.beanSpot.WEB3_4_Poten_BE.global.exceptions.ServiceException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CafeService {

	private final CafeRepository cafeRepository;
	private final MemberRepository memberRepository;
	private final ReviewRepository reviewRepository;
	private final ApplicationRepository applicationRepository;

	//이 부분 관리자가 신청서 승인시 신청서 바탕으로 카페를 생성해주고 owner는 수정만 하는지 아니면 관리자는 신청만 수락하는지 알려주세요
	@Transactional
	public CafeInfoRes createCafe(CafeCreateReq request, Long ownerId) {
		validateFee(request.reservationFee());
		Member owner = memberRepository.findById(ownerId)
			.orElseThrow(() -> new ServiceException("User not found. ID: " + ownerId));

		// MemberType이 OWNER가 아니면 OWNER로 변경
		if (owner.getMemberType() != Member.MemberType.OWNER) {
			owner.changeRoleToOwner();
		}

		//승인된 신청이 있어야만 카페 생성 가능.
		Application approvedApplication = applicationRepository.findByMemberIdAndStatus(ownerId, Status.APPROVED)
			.orElseThrow(() -> new IllegalStateException("An approved application is required."));

		Cafe cafe = Cafe.builder()
			.owner(owner)
			.application(approvedApplication)
			.name(request.name())
			.address(request.address())
			.latitude(0.0) //추후수정
			.longitude(0.0) //추후 수정
			.phone(request.phone())
			.description(request.description())
			.createdAt(LocalDateTime.now())
			.updatedAt(LocalDateTime.now())
			.image(request.image())
			.capacity(request.capacity())
			.reservationFee(request.reservationFee() == null ? java.math.BigDecimal.ZERO : request.reservationFee())
			.disabled(false)
			.build();

		cafeRepository.save(cafe);


		return CafeInfoRes.fromEntity(cafe);
	}

	private void validateFee(java.math.BigDecimal fee) {
		if (fee != null && fee.signum() != 0 && fee.compareTo(new java.math.BigDecimal("0.50")) < 0) {
			throw new ServiceException(400, "The reservation fee must be zero or at least $0.50.");
		}
	}

	@Transactional
	public Page<CafeInfoRes> getCafeList(Pageable pageable) {
		return cafeRepository.findAllByDisabledFalse(pageable)
			.map(cafe -> CafeInfoRes.fromEntity(cafe));
	}

	@Transactional
	public CafeDetailRes getCafeDetail(Long cafeId) {
		Cafe cafe = cafeRepository.findBycafeIdAndDisabledFalse(cafeId)
			.orElseThrow(() -> new CafeNotFoundException(cafeId));

		return CafeDetailRes.fromEntity(cafe);
	}

	@Transactional
	public CafeInfoRes updateCafe(Long cafeId, Long userId, CafeUpdateReq request) {
		Cafe cafe = cafeRepository.findById(cafeId)
			.orElseThrow(() -> new CafeNotFoundException(cafeId));

		if (!cafe.getOwner().getId().equals(userId)) {
			throw new ServiceException(403, "You can only edit your own cafes.");
		}

		validateFee(request.reservationFee());
		cafe.update(request);
		return CafeInfoRes.fromEntity(cafe);
	}

	@Transactional
	public List<CafeInfoRes> searchCafe(String keyword) {
		if (keyword == null || keyword.trim().isEmpty()) {
			throw new IllegalStateException("Enter a search term.");
		}

		List<Cafe> cafes = cafeRepository.searchByKeywordAndDisabledFalse(keyword);

		return cafes.stream()
			.map(cafe -> CafeInfoRes.fromEntity(cafe))
			.collect(Collectors.toList());
	}

	@Transactional
	public void deleteCafe(Long cafeId, Long userId) {
		Cafe cafe = cafeRepository.findById(cafeId)
			.orElseThrow(() -> new CafeNotFoundException(cafeId));

		if (!cafe.getOwner().getId().equals(userId)) {
			throw new ServiceException(403, "You can only delete your own cafes.");
		}

		applicationRepository.delete(cafe.getApplication());
		cafe.disable();
	}

	@Transactional(readOnly = true)
	public Page<AdminCafeListRes> getAdminCafeList(int page, int size) {
		Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
		Page<Cafe> cafePage = cafeRepository.findAllByDisabledFalseWithOwner(pageable);
		return cafePage.map(AdminCafeListRes::fromEntity);
	}

	@Transactional(readOnly = true)
	public Map<String, Object> getCafesAndApplicationsByOwner(Long ownerId, Pageable pageable) {
		Member owner = memberRepository.findById(ownerId)
			.orElseThrow(() -> new ServiceException("User not found. ID: " + ownerId));

		Page<Cafe> cafes = cafeRepository.findByOwnerAndDisabledFalse(owner, pageable);
		List<CafeInfoRes> cafeInfoList = cafes.getContent().stream()
			.map(cafe -> CafeInfoRes.fromEntity(cafe))
			.collect(Collectors.toList());

		List<Application> pendingApplications = applicationRepository
			.findAllByMemberIdAndStatus(ownerId, Status.PENDING);

		List<CafeApplicationRes> pendingList = pendingApplications.stream()
			.map(application -> CafeApplicationRes.fromEntity(null, application))
			.collect(Collectors.toList());

		Map<String, Object> result = new HashMap<>();
		result.put("cafes", new PageImpl<>(cafeInfoList, pageable, cafes.getTotalElements()));
		result.put("pendingApplications", pendingList);

		return result;
	}
}