package com.clinic.appointment.common;

import com.clinic.appointment.domain.ClinicSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 乐观锁冲突的对外文案已经在全局异常处理里写死。
 */
@DisplayName("错误码约定")
class ApiErrorContractTest {

    @Test
    @DisplayName("乐观锁冲突映射为 400「号源繁忙，请重试」")
    void 乐观锁冲突映射为号源繁忙() {
        ResponseEntity<ApiResponse<Void>> response = new GlobalExceptionHandler()
                .optimistic(new ObjectOptimisticLockingFailureException(ClinicSlot.class, 1L));
        assertEquals(400, response.getStatusCode().value());
        assertEquals(400, response.getBody().code());
        assertEquals("号源繁忙，请重试", response.getBody().message());
        assertNull(response.getBody().data());
    }
}
