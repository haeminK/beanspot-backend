package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.controller;

import com.beanSpot.WEB3_4_Poten_BE.domain.oauth.SecurityUser;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.ReservationPatchReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.ReservationPostReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.SeatCountReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.TimeSlotsReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.res.*;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.TimeSlot;

import java.time.LocalDate;
import java.util.List;

public interface ReservationApi {

    @Operation(summary = "Create a reservation")
    public ResponseEntity<ReservationPostRes> createReservation(
            @PathVariable Long cafeId,
            ReservationPostReq dto,
            SecurityUser user
    );

    @Operation(summary = "Update a reservation")
    public ResponseEntity<ReservationPostRes> updateReservation(
            ReservationPatchReq dto,
            Long reservationId,
            SecurityUser user
    );

    @Operation(summary = "Check out early")
    public ResponseEntity<Void> checkout(
            Long reservationId,
            SecurityUser user
    );

    @Operation(summary = "Cancel a reservation")
    public ResponseEntity<Void> deleteReservation(
            Long reservationId,
            SecurityUser user
    );

    @Operation(summary = "List available time slots")
    public ResponseEntity<List<TimeSlot>> getAvailableTimeSlots(
            Long cafeId,
            TimeSlotsReq req
    );

    @Operation(summary = "Get reservation details")
    public ResponseEntity<ReservationDetailRes> getReservationDetail(
            Long reservationId,
            SecurityUser user
    );

    @Operation(summary = "List my reservations", description = "Use the reservation ID as the pagination cursor.")
    public ResponseEntity<List<UserReservationRes>> getUserReservations(
            Long cursorId,
            SecurityUser user
    );


    @Operation(summary = "List reservations for one cafe by date")
    public ResponseEntity<List<CafeReservationRes>> getCafeReservations(
            Long cafeId,
            LocalDate date,
            SecurityUser user
    );

    @Operation(summary = "List reservations for all my cafes", description = "Filter reservations across all owned cafes by date.")
    public ResponseEntity<List<CafeReservationRes>> getOwnerReservations(
        LocalDate date,
        SecurityUser user
    );
}
