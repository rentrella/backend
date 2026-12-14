package com.example.rentrella.admin.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminActionResponse(String status, String msg) {

    public static AdminActionResponse success() {
        return new AdminActionResponse("success", null);
    }

    public static AdminActionResponse of(String msg) {
        return new AdminActionResponse("success", msg);
    }
}
