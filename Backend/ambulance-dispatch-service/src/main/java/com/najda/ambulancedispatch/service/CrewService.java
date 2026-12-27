package com.najda.ambulancedispatch.service;

import com.najda.ambulancedispatch.dto.CrewMemberRequest;
import com.najda.ambulancedispatch.dto.CrewRequest;
import com.najda.ambulancedispatch.dto.CrewResponse;
import com.najda.ambulancedispatch.entity.Ambulance;
import com.najda.ambulancedispatch.entity.AmbulanceStatus;
import com.najda.ambulancedispatch.entity.Crew;
import com.najda.ambulancedispatch.entity.CrewMember;
import com.najda.ambulancedispatch.exception.BadRequestException;
import com.najda.ambulancedispatch.exception.ConflictException;
import com.najda.ambulancedispatch.exception.ResourceNotFoundException;
import com.najda.ambulancedispatch.mapper.DispatchMapper;
import com.najda.ambulancedispatch.repository.AmbulanceRepository;
import com.najda.ambulancedispatch.repository.CrewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class CrewService {

    private final CrewRepository crewRepository;
    private final AmbulanceRepository ambulanceRepository;

    @Transactional(readOnly = true)
    public List<CrewResponse> search(Boolean active, Long ambulanceId) {
        return crewRepository.search(active).stream()
                .filter(c -> ambulanceId == null
                        || (c.getAmbulance() != null && c.getAmbulance().getId().equals(ambulanceId)))
                .map(DispatchMapper::toCrewResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CrewResponse findById(Long id) {
        return DispatchMapper.toCrewResponse(getCrew(id));
    }

    public CrewResponse create(CrewRequest request) {
        boolean active = request.active() == null || request.active();
        Instant shiftStart = request.shiftStart() != null ? request.shiftStart() : Instant.now();
        Instant shiftEnd = request.shiftEnd() != null ? request.shiftEnd() : shiftStart.plus(12, ChronoUnit.HOURS);
        validateShiftWindow(shiftStart, shiftEnd);

        Ambulance targetAmbulance = null;
        if (request.ambulanceId() != null && request.ambulanceId() > 0) {
            targetAmbulance = ambulanceRepository.findById(request.ambulanceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ambulance", request.ambulanceId()));
            if (active && targetAmbulance.getCrew() != null && targetAmbulance.getCrew().isActive()) {
                throw new ConflictException("Ambulance " + targetAmbulance.getId() + " already has an active crew");
            }
        }

        Crew crew = new Crew(request.name().trim(), active, shiftStart, shiftEnd);
        for (CrewMemberRequest m : request.members()) {
            crew.addMember(new CrewMember(m.fullName().trim(), m.role(), m.phone(), m.keycloakUserId()));
        }
        Crew saved = crewRepository.save(crew);

        if (targetAmbulance != null) {
            targetAmbulance.setCrew(saved);
            ambulanceRepository.save(targetAmbulance);
            saved.setAmbulance(targetAmbulance);
        }
        return DispatchMapper.toCrewResponse(saved);
    }

    public CrewResponse update(Long id, CrewRequest request) {
        Crew crew = getCrew(id);
        boolean active = request.active() == null ? crew.isActive() : request.active();

        if (!active && crew.isActive() && crew.getAmbulance() != null
                && crew.getAmbulance().getStatus() == AmbulanceStatus.BUSY) {
            throw new ConflictException("Cannot deactivate crew while its ambulance is BUSY on a dispatch");
        }

        Instant shiftStart = request.shiftStart() != null ? request.shiftStart() : crew.getShiftStart();
        Instant shiftEnd = request.shiftEnd() != null ? request.shiftEnd() : crew.getShiftEnd();
        validateShiftWindow(shiftStart, shiftEnd);

        crew.setName(request.name().trim());
        crew.setActive(active);
        crew.setShiftStart(shiftStart);
        crew.setShiftEnd(shiftEnd);
        crew.clearMembers();
        for (CrewMemberRequest m : request.members()) {
            crew.addMember(new CrewMember(m.fullName().trim(), m.role(), m.phone(), m.keycloakUserId()));
        }

        if (request.ambulanceId() != null) {
            if (request.ambulanceId() <= 0) {
                if (crew.getAmbulance() != null) {
                    if (crew.getAmbulance().getStatus() == AmbulanceStatus.BUSY) {
                        throw new ConflictException("Cannot unassign crew while its ambulance is BUSY on a dispatch");
                    }
                    Ambulance prev = crew.getAmbulance();
                    prev.setCrew(null);
                    ambulanceRepository.save(prev);
                    crew.setAmbulance(null);
                }
            } else {
                Ambulance target = ambulanceRepository.findById(request.ambulanceId())
                        .orElseThrow(() -> new ResourceNotFoundException("Ambulance", request.ambulanceId()));
                if (active && target.getCrew() != null && !target.getCrew().getId().equals(id) && target.getCrew().isActive()) {
                    throw new ConflictException("Ambulance " + target.getId() + " already has another active crew");
                }
                if (crew.getAmbulance() != null && !crew.getAmbulance().getId().equals(target.getId())) {
                    if (crew.getAmbulance().getStatus() == AmbulanceStatus.BUSY) {
                        throw new ConflictException("Cannot move crew while its current ambulance is BUSY on a dispatch");
                    }
                    Ambulance prev = crew.getAmbulance();
                    prev.setCrew(null);
                    ambulanceRepository.save(prev);
                }
                target.setCrew(crew);
                ambulanceRepository.save(target);
                crew.setAmbulance(target);
            }
        }

        return DispatchMapper.toCrewResponse(crewRepository.save(crew));
    }

    public CrewResponse setActivation(Long id, boolean active) {
        Crew crew = getCrew(id);
        if (!active && crew.getAmbulance() != null && crew.getAmbulance().getStatus() == AmbulanceStatus.BUSY) {
            throw new ConflictException("Cannot deactivate crew while its ambulance is BUSY on a dispatch");
        }
        crew.setActive(active);
        return DispatchMapper.toCrewResponse(crewRepository.save(crew));
    }

    public CrewResponse addMember(Long crewId, CrewMemberRequest request) {
        Crew crew = getCrew(crewId);
        crew.addMember(new CrewMember(request.fullName().trim(), request.role(),
                request.phone(), request.keycloakUserId()));
        return DispatchMapper.toCrewResponse(crewRepository.save(crew));
    }

    public CrewResponse removeMember(Long crewId, Long memberId) {
        Crew crew = getCrew(crewId);
        if (crew.getMembers().size() <= 1) {
            throw new ConflictException("A crew must retain at least one member");
        }
        CrewMember target = crew.getMembers().stream()
                .filter(m -> m.getId().equals(memberId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("CrewMember", memberId));
        crew.removeMember(target);
        return DispatchMapper.toCrewResponse(crewRepository.save(crew));
    }

    public void delete(Long id) {
        Crew crew = getCrew(id);
        if (crew.isActive() && crew.getAmbulance() != null
                && crew.getAmbulance().getStatus() == AmbulanceStatus.BUSY) {
            throw new ConflictException("Cannot delete an active crew while its ambulance is BUSY");
        }
        if (crew.getAmbulance() != null) {
            Ambulance amb = crew.getAmbulance();
            amb.setCrew(null);
            ambulanceRepository.save(amb);
        }
        crewRepository.delete(crew);
    }

    private Crew getCrew(Long id) {
        return crewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Crew", id));
    }

    private void validateShiftWindow(Instant shiftStart, Instant shiftEnd) {
        if (!shiftEnd.isAfter(shiftStart)) {
            throw new BadRequestException("shiftEnd must be after shiftStart");
        }
    }
}
