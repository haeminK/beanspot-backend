package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.service;

import com.beanSpot.WEB3_4_Poten_BE.domain.application.entity.Application;
import com.beanSpot.WEB3_4_Poten_BE.domain.application.entity.Status;
import com.beanSpot.WEB3_4_Poten_BE.domain.application.repository.ApplicationRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.entity.Cafe;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.repository.CafeRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.member.entity.Member;
import com.beanSpot.WEB3_4_Poten_BE.domain.member.repository.MemberRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.MockTimeProvider;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.ReservationPatchReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.ReservationPostReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.TimeSlot;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.repository.TimeSlotRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.payment.service.PaymentService;
import com.beanSpot.WEB3_4_Poten_BE.global.exceptions.ServiceException;
import org.springframework.transaction.support.TransactionTemplate;
import static org.mockito.Mockito.*;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.TimeSlotsReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.res.*;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.Reservation;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.ReservationStatus;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.repository.ReservationRepository;
import com.beanSpot.WEB3_4_Poten_BE.global.util.timeProvider.TimeProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("test")
@DataJpaTest
@Transactional
class ReservationServiceTest {

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private CafeRepository cafeRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private TimeSlotRepository slots;
    @Autowired
    private TransactionTemplate transactions;
    private final SoldOutCache cache = mock(SoldOutCache.class);
    private TimeSlot slot;
    private ReservationService reservationService;

    private MockTimeProvider timeProvider;



    private Cafe cafe;
    private Member member1;
    private Member member2;
    private Reservation reservation1;
    private Reservation reservation2;
    private Reservation reservation3;
    private Reservation reservation4;

    @BeforeEach
    void setUp() {
        member1 = Member.builder()
                .email("user1@google.com")
                .name("user1")
                .phoneNumber("010-1234-1234")
                .memberType(Member.MemberType.USER)
                .oAuthId("user1")
                .password("1234")
                .username("user1")
                .build();

        member2 = Member.builder()
                .email("user2@google.com")
                .name("user2")
                .memberType(Member.MemberType.USER)
                .phoneNumber("010-1234-5678")
                .oAuthId("user2")
                .password("1234")
                .username("user2")
                .build();



        member1 = memberRepository.save(member1);
        member2 = memberRepository.save(member2);

        Application application = Application.builder()
                .address("sdf")
                .name("starbucks")
                .status(Status.APPROVED)
                .member(member1)
                .createdAt(LocalDateTime.now())
                .phone("0101")
                .build();

        applicationRepository.save(application);

        // 테스트용 Cafe 및 Reservation 저장
        cafe = Cafe.builder()
                .name("cafe1")
                .application(application)
                .owner(member1)
                .image("a")
                .address("seoul")
                .capacity(5)
                .disabled(false)
                .latitude(1.0)
                .longitude(2.0)
                .phone("010-1234-5678")
                .description("nice place")
                .createdAt(LocalDateTime.of(2025, 1, 1, 0, 0))
                .build();
        cafe = cafeRepository.save(cafe);

        timeProvider = new MockTimeProvider(LocalDateTime.of(2025, 1, 1, 8, 0));
        slot = slots.save(TimeSlot.builder().cafe(cafe).date(timeProvider.now().toLocalDate())
                .startTime(java.time.LocalTime.NOON).minSeatCapacity(1).maxSeatCapacity(4).maxQuantity(1).build());
        reservationService = new ReservationService(reservationRepository, cafeRepository, timeProvider,
                slots, cache, transactions, mock(PaymentService.class));

        reservation1 = Reservation.builder()
                .cafe(cafe)
                .member(member1)
                .startTime(LocalDateTime.of(2025, 1, 1, 12, 0))
                .endTime(LocalDateTime.of(2025, 1, 1, 13, 0))
                .partySize(2)
                .status(ReservationStatus.CONFIRMED)
                .build();

        reservation2 = Reservation.builder()
                .cafe(cafe)
                .member(member2)
                .startTime(LocalDateTime.of(2025, 1, 1, 10, 0))
                .endTime(LocalDateTime.of(2025, 1, 1, 12, 0))
                .status(ReservationStatus.CONFIRMED)
                .partySize(4)
                .build();
        reservation2 = reservationRepository.save(reservation2);

        reservation3 = Reservation.builder()
                .cafe(cafe)
                .member(member2)
                .startTime(LocalDateTime.of(2025, 1, 1, 12, 30))
                .endTime(LocalDateTime.of(2025, 1, 1, 14, 0))
                .status(ReservationStatus.CONFIRMED)
                .partySize(3)
                .build();
        reservation3 = reservationRepository.save(reservation3);

        reservation4 = Reservation.builder()
                .cafe(cafe)
                .member(member2)
                .startTime(LocalDateTime.of(2025, 1, 1, 12, 0))
                .endTime(LocalDateTime.of(2025, 1, 1, 13, 0))
                .status(ReservationStatus.CANCELLED)
                .partySize(5)
                .build();
        reservation4 = reservationRepository.save(reservation4);

        for (int i=0; i<12; ++i) {
            Reservation reservation = Reservation.builder()
                    .cafe(cafe)
                    .member(member1)
                    .startTime(LocalDateTime.of(2025, (i)%12+1, 5, 12, 0))
                    .partySize(2)
                    .status(ReservationStatus.CONFIRMED)
                    .build();
            reservationRepository.save(reservation);
        }
    }

    private ReservationPostRes book() {
        return reservationService.createReservation(cafe.getCafeId(),
                ReservationPostReq.builder().slotId(slot.getId()).partySize(2).build(), member1);
    }

    @Test
    void lastBookingMarksSlotAndDatabaseRejectsOverflow() {
        assertEquals(ReservationStatus.CONFIRMED, book().getStatus());
        verify(cache).mark(slot.getId(), java.time.Duration.ofSeconds(30));
        assertEquals(409, assertThrows(ServiceException.class, this::book).getResultCode());
    }

    @Test
    void cachedSoldOutRejectsBeforeAllocation() {
        when(cache.exists(slot.getId())).thenReturn(true);
        assertEquals(409, assertThrows(ServiceException.class, this::book).getResultCode());
        verify(cache, never()).mark(any(), any());
    }

    @Test
    void ownerCanChangePartyWithinSlot() {
        var request = ReservationPatchReq.builder().partySize(3).build();
        assertEquals(3, reservationService.updateReservation(book().getReservationId(), request, member1).getPartySize());
    }

    @Test
    void cancellationReleasesSlot() {
        reservationService.cancelReservation(book().getReservationId(), member1);
        verify(cache).evict(slot.getId());
        assertEquals(ReservationStatus.CONFIRMED, book().getStatus());
    }

    @Test
    void anotherUserCannotChangeBooking() {
        Long id = book().getReservationId();
        var request = ReservationPatchReq.builder().partySize(3).build();
        assertThrows(ServiceException.class, () -> reservationService.updateReservation(id, request, member2));
    }

    @Test
    void soldOutSlotIsHidden() {
        var request = new TimeSlotsReq(slot.getDate(), 2);
        assertEquals(1, reservationService.getTimeSlotsByDate(cafe.getCafeId(), request).size());
        book();
        assertTrue(reservationService.getTimeSlotsByDate(cafe.getCafeId(), request).isEmpty());
    }

    @Test
    void paymentMustMatchCurrencyAndExactAmount() {
        Cafe paidCafe = Cafe.builder().reservationFee(new java.math.BigDecimal("10.99")).build();
        Reservation reservation = Reservation.builder().amountCents(
                paidCafe.getReservationFee().movePointRight(2).longValueExact()).build();
        assertTrue(reservation.matchesPayment("usd", 1099));
        assertFalse(reservation.matchesPayment("krw", 1099));
        assertFalse(reservation.matchesPayment("usd", 1098));
    }

    @Test
    void paymentAtExpiryRequiresRefund() {
        Reservation hold = Reservation.builder().status(ReservationStatus.HOLD)
                .expiresAt(timeProvider.now()).startTime(timeProvider.now().plusHours(1)).build();
        hold.paid("pi_test", timeProvider.now());
        assertEquals(ReservationStatus.CANCELLED, hold.getStatus());
        assertTrue(hold.isRefundPending());
    }

    @Test
    @DisplayName("유저 예약 조회")
    void t8() {
        List<UserReservationRes> page1 = reservationService.getUserReservations(member1.getId(), null);
        List<UserReservationRes> page2 = reservationService.getUserReservations(member1.getId(), page1.getLast().getReservationId());

        assertEquals(10, page1.size());
        assertEquals(2, page2.size());
    }

    @Test
    @DisplayName("카페 예약 조회")
    void t9() {
        List<CafeReservationRes> res = reservationService.getCafeReservations(cafe.getCafeId(), LocalDate.of(2025, 1, 1), member1.getId());

        assertEquals(3, res.size());

        LocalDateTime prev = LocalDateTime.MIN;
        for (CafeReservationRes r : res) {
            assertTrue(prev.isBefore(r.startTime()) || prev.isEqual(r.startTime()));
        }
    }

    @Test
    @DisplayName("카페 예약 조회")
    void t10() {
        List<CafeReservationRes> res = reservationService.getOwnerReservations(LocalDate.of(2025, 1, 1), member1.getId());

        assertEquals(3, res.size());

        LocalDateTime prev = LocalDateTime.MIN;
        for (CafeReservationRes r : res) {
            assertTrue(prev.isBefore(r.startTime()) || prev.isEqual(r.startTime()));
        }
    }
}
