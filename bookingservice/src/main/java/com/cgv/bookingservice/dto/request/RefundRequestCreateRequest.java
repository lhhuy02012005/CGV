package com.cgv.bookingservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RefundRequestCreateRequest {
    @NotBlank(message = "Vui lòng nhập lý do hủy vé")
    @Size(max = 500, message = "Lý do tối đa 500 ký tự")
    String reason;
}
