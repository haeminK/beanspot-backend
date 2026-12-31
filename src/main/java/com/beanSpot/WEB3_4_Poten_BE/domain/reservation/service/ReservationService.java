package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.service;

import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.entity.Cafe;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.repository.CafeRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.member.entity.Member;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.SlotUsage;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.ReservationPostReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.TimeSlotsReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.res.*;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.Reservation;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.ReservationStatus;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.TimeSlot;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.repository.ReservationRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.repository.TimeSlotRepository;
import com.beanSpot.WEB3_4_Poten_BE.global.exceptions.ServiceException;
import com.beanSpot.WEB3_4_Poten_BE.global.util.timeProvider.TimeProvider;
import com.beanSpot.WEB3_4_Poten_BE.domain.payment.service.PaymentService;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.ReservationPatchReq;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final CafeRepository cafeRepository;
    private final TimeProvider timeProvider;
    private final TimeSlotRepository timeSlotRepository;
    private final SoldOutCache soldOutCacheService;
    private final TransactionTemplate transactions;
    private final PaymentService payments;

    private static final int HOLD_MINUTES = 5;

    private record Allocation(Reservation reservation, LocalDateTime soldOutUntil) {}

    public ReservationPostRes createReservation(Long cafeId, ReservationPostReq dto, Member member) {
        if (soldOutCacheService.exists(dto.getSlotId())) throw soldOut();
        Allocation result = transactions.execute(tx -> allocate(cafeId, dto, member));
        if (result.soldOutUntil() != null) {
            soldOutCacheService.mark(dto.getSlotId(), Duration.between(timeProvider.now(), result.soldOutUntil()));
        }
        Reservation reservation = result.reservation();
        if (reservation == null) throw soldOut();
        if (reservation.getAmountCents() == 0) return ReservationPostRes.from(reservation);
        try {
            String url = payments.checkout(reservation);
            return ReservationPostRes.from(reservation, url);
        } catch (RuntimeException failure) {
            payments.releaseHold(reservation.getId());
            throw failure;
        }
    }

    private ServiceException soldOut() {
        return new ServiceException(409, "This time slot is sold out.");
    }

    private Allocation allocate(Long cafeId, ReservationPostReq dto, Member member) {
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(dto.getSlotId())
                .orElseThrow(() -> new ServiceException(404, "Time slot not found."));
        Cafe cafe = slot.getCafe();
        LocalDateTime now = timeProvider.now();
        LocalDateTime start = slot.getDate().atTime(slot.getStartTime());
        if (!cafeId.equals(cafe.getCafeId()) || cafe.isDisabled() || !start.isAfter(now)) {
            throw new ServiceException(400, "This time slot is unavailable.");
        }
        validateSize(slot, dto.getPartySize());
        SlotUsage usage = reservationRepository.getSlotUsage(slot.getId(), now,
                ReservationStatus.HOLD, ReservationStatus.CONFIRMED);
        long remaining = slot.getMaxQuantity() - usage.used();
        LocalDateTime until = now.plusSeconds(30);
        if (usage.earliestHoldExpiry() != null && usage.earliestHoldExpiry().isBefore(until)) {
            until = usage.earliestHoldExpiry();
        }
        if (remaining <= 0) return new Allocation(null, until);

        BigDecimal fee = cafe.getReservationFee();
        if (fee == null) throw new ServiceException(409, "The cafe must set its reservation fee in USD.");
        long amount = fee.movePointRight(2).longValueExact();
        if (amount < 0 || (amount > 0 && amount < 50)) {
            throw new ServiceException(400, "The reservation fee must be zero or at least $0.50.");
        }
        LocalDateTime expiry = now.plusMinutes(HOLD_MINUTES);
        if (amount > 0 && start.isBefore(expiry)) {
            throw new ServiceException(409, "Paid reservations must be made at least " + HOLD_MINUTES + " minutes in advance.");
        }
        Reservation reservation = Reservation.of(dto, cafe, member, slot, expiry, amount);
        if (amount == 0) reservation.updateStatus(ReservationStatus.CONFIRMED);
        reservationRepository.save(reservation);
        return new Allocation(reservation, remaining == 1 ? until : null);
    }

    private void validateSize(TimeSlot slot, int size) {
        if (size < slot.getMinSeatCapacity() || size > slot.getMaxSeatCapacity()) {
            throw new ServiceException(400, "The party size is outside the range allowed for this slot.");
        }
    }

    private Reservation owned(long id, Member member) {
        Reservation reservation = reservationRepository.lockById(id)
                .orElseThrow(() -> new ServiceException(404, "Reservation not found."));
        if (!reservation.isOwner(member)) throw new ServiceException(403, "You can only change your own reservations.");
        return reservation;
    }

    public void cancelReservation(long reservationId, Member member) {
        Long slotId = transactions.execute(tx -> {
            Reservation reservation = owned(reservationId, member);
            if (reservation.getStatus() != ReservationStatus.CANCELLED) {
                if (!timeProvider.now().isBefore(reservation.getStartTime())) {
                    throw new ServiceException(409, "This reservation has already started.");
                }
                reservation.cancel();
            }
            return reservation.getTimeSlot() == null ? null : reservation.getTimeSlot().getId();
        });
        if (slotId != null) soldOutCacheService.evict(slotId);
        payments.expireCheckout(reservationId);
        payments.refundIfPending(reservationId);
    }

    @Transactional
    public ReservationPostRes updateReservation(Long id, ReservationPatchReq dto, Member member) {
        Reservation reservation = owned(id, member);
        if (reservation.getStatus() != ReservationStatus.CONFIRMED ||
                !timeProvider.now().isBefore(reservation.getStartTime())) {
            throw new ServiceException(409, "This reservation cannot be changed.");
        }
        var period = dto.getReservationTime();
        if (period != null && (!period.startTime().equals(reservation.getStartTime())
                || !period.endTime().equals(reservation.getEndTime()))) {
            throw new ServiceException(409, "To change the time, cancel this reservation and book a new slot.");
        }
        if (reservation.getTimeSlot() != null) validateSize(reservation.getTimeSlot(), dto.getPartySize());
        reservation.update(reservation.getStartTime(), reservation.getEndTime(), dto.getPartySize());
        return ReservationPostRes.from(reservation);
    }

    @Transactional
    public void checkout(long id, Member member) {
        Reservation reservation = owned(id, member);
        LocalDateTime now = timeProvider.now();
        if (reservation.getStatus() != ReservationStatus.CONFIRMED || now.isBefore(reservation.getStartTime())
                || !now.isBefore(reservation.getEndTime())) {
            throw new ServiceException(409, "You can only check out during your reservation.");
        }
        reservation.update(reservation.getStartTime(), now, reservation.getPartySize());
    }

    @Transactional(readOnly = true)
    public List<TimeSlot> getTimeSlotsByDate(long cafeId, TimeSlotsReq req) {
        LocalDateTime now = timeProvider.now();
        LocalDateTime cutoff = now.plusMinutes(HOLD_MINUTES);
        return timeSlotRepository.findAvailableTimeSlots(cafeId, req.selectedDate(), req.partySize(),
                now.toLocalDate(), now.toLocalTime(), now, cutoff.toLocalDate(), cutoff.toLocalTime());
    }

    // 예약 상세 조회
    @Transactional(readOnly = true)
    public ReservationDetailRes getReservationDetail(Long reservationId, Member member) {

        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ServiceException(400, "Reservation not found."));

        if (!reservation.isOwner(member) && !reservation.getCafe().getOwner().getId().equals(member.getId())) {
            throw new ServiceException(400, "You do not have permission to view this reservation.");
        }

        return ReservationDetailRes.from(reservation);
    }

    //특정 사용자의 예약 목록 조회
    @Transactional(readOnly = true)
    public List<UserReservationRes> getUserReservations(Long userId, Long cursorId) {
        List<Reservation> reservations = reservationRepository.findReservationsByMemberId(userId, cursorId,10);

        return reservations.stream()
                .map(UserReservationRes::from)
                .collect(Collectors.toList());
    }

    //특정 카페의 예약 조회 (날짜 기준 필터링)
    @Transactional(readOnly = true)
    public List<CafeReservationRes> getCafeReservations(Long cafeId, LocalDate date, Long ownerId) {

        Cafe cafe = cafeRepository.findById(cafeId)
                .orElseThrow(() -> new ServiceException(400, "Cafe not found."));

        if (!ownerId.equals(cafe.getOwner().getId())) {
            throw new ServiceException(400, "You do not have access to this cafe.");
        }

        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime startOfNextDay = startOfDay.plusDays(1);

        List<Reservation> reservations = reservationRepository.findByCafeIdAndDate(cafeId, startOfDay, startOfNextDay);

        return reservations.stream()
                .map(CafeReservationRes::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CafeReservationRes> getOwnerReservations(LocalDate date, Long ownerId) {
        List<Cafe> ownerCafes = cafeRepository.findByOwnerId(ownerId);

        if (ownerCafes.isEmpty()) {
            throw new ServiceException(404, "No cafes found for this owner.");
        }

        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime startOfNextDay = startOfDay.plusDays(1);

        List<CafeReservationRes> allReservations = new ArrayList<>();

        for (Cafe cafe : ownerCafes) {
            List<Reservation> reservations = reservationRepository.findByCafeIdAndDate(cafe.getCafeId(), startOfDay, startOfNextDay);
            List<CafeReservationRes> cafeReservations = reservations.stream()
                    .map(CafeReservationRes::from)
                    .toList();
            allReservations.addAll(cafeReservations);
        }

        return allReservations;
    }
}
