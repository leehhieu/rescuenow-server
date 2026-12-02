package com.example.rescueserver.request;

import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;

/** Hành động không hợp lệ ở trạng thái hiện tại của yêu cầu → 409 {@code INVALID_STATE_TRANSITION}. */
public class InvalidStateTransitionException extends ApiException {

    public InvalidStateTransitionException(String action, RequestStatus current) {
        super(ErrorCode.INVALID_STATE_TRANSITION,
                "Không thể " + action + " khi yêu cầu đang ở trạng thái \"" + current.label() + "\"");
    }
}
