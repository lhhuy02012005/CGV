package com.cgv.identityservice.config;

import com.cgv.identityservice.entity.MemberShipTier;
import com.cgv.identityservice.repository.MemberShipTierRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class DataInitializer implements CommandLineRunner {

    MemberShipTierRepository memberShipTierRepository;

    @Override
    public void run(String... args) {
        initMembershipTiers();
    }

    private void initMembershipTiers() {
        if (!memberShipTierRepository.existsById("MEMBER")) {
            memberShipTierRepository.save(MemberShipTier.builder()
                    .code("MEMBER")
                    .name("Thành viên Tiêu chuẩn")
                    .minSpend(BigDecimal.ZERO)
                    .description("Hạng mặc định khi đăng ký tài khoản. Dùng được các mã ưu đãi dành cho mọi khách hàng và cho thành viên.")
                    .build());
            log.info("Created MemberShipTier: MEMBER");
        }

        if (!memberShipTierRepository.existsById("SILVER")) {
            memberShipTierRepository.save(MemberShipTier.builder()
                    .code("SILVER")
                    .name("Thành viên Bạc")
                    .minSpend(BigDecimal.valueOf(2_000_000))
                    .description("Dùng thêm được các mã ưu đãi dành cho hạng Bạc trở lên.")
                    .build());
            log.info("Created MemberShipTier: SILVER");
        }

        if (!memberShipTierRepository.existsById("GOLD")) {
            memberShipTierRepository.save(MemberShipTier.builder()
                    .code("GOLD")
                    .name("Thành viên Vàng")
                    .minSpend(BigDecimal.valueOf(5_000_000))
                    .description("Dùng thêm được các mã ưu đãi dành cho hạng Vàng trở lên.")
                    .build());
            log.info("Created MemberShipTier: GOLD");
        }

        if (!memberShipTierRepository.existsById("PLATINUM")) {
            memberShipTierRepository.save(MemberShipTier.builder()
                    .code("PLATINUM")
                    .name("Thành viên Bạch Kim")
                    .minSpend(BigDecimal.valueOf(15_000_000))
                    .description("Dùng được mọi mã ưu đãi theo hạng, kể cả mã dành riêng cho hạng Bạch Kim.")
                    .build());
            log.info("Created MemberShipTier: PLATINUM");
        }
    }
}
