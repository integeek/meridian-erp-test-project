package com.erp.hrm.service;

import com.erp.common.exception.ResourceNotFoundException;
import com.erp.hrm.entity.Leave;
import com.erp.hrm.entity.LeaveType;
import com.erp.hrm.enums.LeaveStatus;
import com.erp.hrm.repository.LeaveRepository;
import com.erp.hrm.repository.LeaveTypeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    @Mock private LeaveRepository leaveRepository;
    @Mock private LeaveTypeRepository leaveTypeRepository;
    @InjectMocks private LeaveService leaveService;

    // Helpers (Avoid repetitive writing for item creation for example)
    private Leave leaveWithStatus(UUID id, LeaveStatus status) {
        Leave leave = new Leave();
        leave.setId(id);
        leave.setStatus(status);
        return leave;
    }

    // AUD-01
    @Test
    void updateStatus_pendingToApproved_changesStatusAndSaves() {
        // Accept case
        UUID id = UUID.randomUUID();
        Leave leave = leaveWithStatus(id, LeaveStatus.PENDING);
        when(leaveRepository.findById(id)).thenReturn(Optional.of(leave));

        leaveService.updateStatus(id, LeaveStatus.APPROVED);

        assertThat(leave.getStatus()).isEqualTo(LeaveStatus.APPROVED);
        verify(leaveRepository).save(leave);   // the change must be persisted
    }

    @Test
    void updateStatus_pendingToRejected_changesStatusAndSaves() {
        // Reject case
        UUID id = UUID.randomUUID();
        Leave leave = leaveWithStatus(id, LeaveStatus.PENDING);
        when(leaveRepository.findById(id)).thenReturn(Optional.of(leave));

        leaveService.updateStatus(id, LeaveStatus.REJECTED);

        assertThat(leave.getStatus()).isEqualTo(LeaveStatus.REJECTED);
        verify(leaveRepository).save(leave);
    }

    @ParameterizedTest(name = "pending -> {0}")
    @EnumSource(LeaveStatus.class)
    void updateStatus_setsExactlyTheRequestedStatus(LeaveStatus target) {
        // Equivalence classes: one row per status of the enum
        UUID id = UUID.randomUUID();
        Leave leave = leaveWithStatus(id, LeaveStatus.PENDING);
        when(leaveRepository.findById(id)).thenReturn(Optional.of(leave));

        leaveService.updateStatus(id, target);

        assertThat(leave.getStatus()).isEqualTo(target);
    }

    @Test
    void updateStatus_unknownId_throwsAndSavesNothing() {
        UUID id = UUID.randomUUID();
        when(leaveRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> leaveService.updateStatus(id, LeaveStatus.APPROVED))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(leaveRepository, never()).save(any(Leave.class));
    }

    //  EXTRA (not in manual test case): CRUD testing
    @Test
    void get_existingId_returnsTheLeave() {
        UUID id = UUID.randomUUID();
        Leave leave = leaveWithStatus(id, LeaveStatus.PENDING);
        when(leaveRepository.findById(id)).thenReturn(Optional.of(leave));

        assertThat(leaveService.get(id)).isSameAs(leave);
    }

    @Test
    void get_unknownId_throwsResourceNotFound() {
        UUID id = UUID.randomUUID();
        when(leaveRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> leaveService.get(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void save_returnsTheSavedLeave() {
        Leave leave = new Leave();
        leave.setStartDate(LocalDate.of(2026, 12, 14));
        leave.setEndDate(LocalDate.of(2026, 12, 15));
        when(leaveRepository.save(leave)).thenReturn(leave);

        Leave saved = leaveService.save(leave);

        assertThat(saved.getStartDate()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(saved.getEndDate()).isEqualTo(LocalDate.of(2026, 12, 15));
        verify(leaveRepository).save(leave);
    }

    @Test
    void delete_callsRepository() {
        UUID id = UUID.randomUUID();

        leaveService.delete(id);

        verify(leaveRepository).deleteById(id);
    }

    @Test
    void list_returnsThePageOfTheRepository() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Leave> page = new PageImpl<>(List.of(new Leave()));
        when(leaveRepository.findAll(pageable)).thenReturn(page);

        assertThat(leaveService.list(pageable)).isSameAs(page);
    }

    // EXTRA (not in manual test case): Ensure leave type: for example if chosen sick leave in drop down, it must return sick leave.
    @Test
    void leaveTypes_areSortedByName() {
        List<LeaveType> types = List.of(new LeaveType());
        when(leaveTypeRepository.findAll(Sort.by("name"))).thenReturn(types);

        assertThat(leaveService.leaveTypes()).isSameAs(types);
    }

    @Test
    void leaveType_unknownId_throwsResourceNotFound() {
        UUID id = UUID.randomUUID();
        when(leaveTypeRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> leaveService.leaveType(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}