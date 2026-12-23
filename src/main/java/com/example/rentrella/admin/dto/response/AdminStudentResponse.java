package com.example.rentrella.admin.dto.response;

import com.example.rentrella.auth.domain.User;
import org.springframework.util.StringUtils;

public record AdminStudentResponse(Long userId, String name, String studentNumber, boolean registered) {
    public static AdminStudentResponse of(User user) {
        return new AdminStudentResponse(user.getId(), user.getName(), user.getStudentNumber(),
                StringUtils.hasText(user.getPassword()));
    }
}
