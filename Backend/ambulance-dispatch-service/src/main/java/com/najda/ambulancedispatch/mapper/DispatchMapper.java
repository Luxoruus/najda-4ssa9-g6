package com.najda.ambulancedispatch.mapper;

import com.najda.ambulancedispatch.dto.*;
import com.najda.ambulancedispatch.entity.*;
import com.najda.ambulancedispatch.util.GeoUtils;

import java.util.List;

public final class DispatchMapper {

    private DispatchMapper() {
    }

    public static AmbulanceResponse toAmbulanceResponse(Ambulance ambulance) {
        AmbulanceResponse.CrewSummary crewSummary = null;
        if (ambulance.getCrew() != null) {
            Crew crew = ambulance.getCrew();
            List<CrewResponse.CrewMemberResponse> members = crew.getMembers().stream()
                    .map(DispatchMapper::toCrewMemberResponse)
                    .toList();
            crewSummary = new AmbulanceResponse.CrewSummary(crew.getId(), crew.getName(), crew.isActive(), members);
        }
        return new AmbulanceResponse(
                ambulance.getId(),
                ambulance.getPlateNumber(),
                ambulance.getType(),
                ambulance.getStatus(),
                ambulance.getBaseName(),
                GeoUtils.getLatitude(ambulance.getLocation()),
                GeoUtils.getLongitude(ambulance.getLocation()),
                ambulance.getLastPositionAt(),
                crewSummary
        );
    }

    public static CrewResponse toCrewResponse(Crew crew) {
        List<CrewResponse.CrewMemberResponse> members = crew.getMembers().stream()
                .map(DispatchMapper::toCrewMemberResponse)
                .toList();
        return new CrewResponse(
                crew.getId(),
                crew.getName(),
                crew.getAmbulance() != null ? crew.getAmbulance().getId() : null,
                crew.getAmbulance() != null ? crew.getAmbulance().getPlateNumber() : null,
                crew.getShiftStart(),
                crew.getShiftEnd(),
                crew.isActive(),
                members
        );
    }

    public static CrewResponse.CrewMemberResponse toCrewMemberResponse(CrewMember member) {
        return new CrewResponse.CrewMemberResponse(
                member.getId(),
                member.getFullName(),
                member.getRole(),
                member.getPhone(),
                member.getKeycloakUserId()
        );
    }

    public static RouteResponse toRouteResponse(Route route) {
        return new RouteResponse(
                route.getId(),
                route.getLeg(),
                route.getOriginLat(),
                route.getOriginLng(),
                route.getDestinationLat(),
                route.getDestinationLng(),
                route.getDistanceKm(),
                route.getDurationMinutes(),
                route.isCurrentLeg()
        );
    }

    public static DispatchResponse toDispatchResponse(Dispatch dispatch) {
        DispatchResponse.PatientSummary patientSummary = new DispatchResponse.PatientSummary(
                dispatch.getPatientId(),
                dispatch.getPatientFullName(),
                dispatch.getPatientPhone(),
                dispatch.getPatientAddress(),
                dispatch.getPatientMedicalNotes()
        );

        Ambulance amb = dispatch.getAmbulance();
        DispatchResponse.AmbulanceSummary ambulanceSummary = amb == null ? null :
                new DispatchResponse.AmbulanceSummary(
                        amb.getId(),
                        amb.getPlateNumber(),
                        amb.getType(),
                        amb.getStatus(),
                        GeoUtils.getLatitude(amb.getLocation()),
                        GeoUtils.getLongitude(amb.getLocation())
                );

        DispatchResponse.HospitalSummary hospitalSummary = dispatch.getHospitalId() == null ? null :
                new DispatchResponse.HospitalSummary(
                        dispatch.getHospitalId(),
                        dispatch.getHospitalName(),
                        dispatch.getHospitalLat(),
                        dispatch.getHospitalLng()
                );

        List<RouteResponse> routes = dispatch.getRoutes().stream()
                .map(DispatchMapper::toRouteResponse)
                .toList();

        return new DispatchResponse(
                dispatch.getId(),
                dispatch.getPatientId(),
                dispatch.getIncidentId(),
                dispatch.getStatus(),
                dispatch.getSeverity(),
                dispatch.getRequiredType(),
                dispatch.getRequiredSpecialty(),
                dispatch.getPickupLat(),
                dispatch.getPickupLng(),
                patientSummary,
                ambulanceSummary,
                hospitalSummary,
                dispatch.getDistanceToPatientKm(),
                dispatch.getEtaToPatientMinutes(),
                dispatch.getDistanceToHospitalKm(),
                dispatch.getEtaToHospitalMinutes(),
                dispatch.getAssignedAt(),
                dispatch.getEnRouteAt(),
                dispatch.getOnSiteAt(),
                dispatch.getTransportingAt(),
                dispatch.getAtHospitalAt(),
                dispatch.getCompletedAt(),
                dispatch.getCancelledAt(),
                dispatch.getCancelReason(),
                routes
        );
    }

    public static OutboxEventResponse toOutboxResponse(OutboxEvent event) {
        return new OutboxEventResponse(
                event.getId(),
                event.getEventId(),
                event.getEventType(),
                event.getRoutingKey(),
                event.getPatientId(),
                event.getDispatchId(),
                event.getIncidentId(),
                event.getPublishStatus(),
                event.getCreatedAt(),
                event.getPayloadJson()
        );
    }
}
