package com.vikim.beastback.auth;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.Optional;

@Mapper
public interface AuthMapper {

    @Select("""
            select exists(
                select 1
                from users
                where phone_number = #{phoneNumber}
            )
            """)
    boolean isAlreadyRegistered(String phoneNumber);

    @Select("""
            select id
            from users u
            where phone_number = #{phoneNumber}
            """)
    Optional<Long> findByPhoneNumber(String phoneNumber);

    @Insert("""
        insert into users(phone_number)
        values(#{phoneNumber})
    """)
    @Options(
            useGeneratedKeys = true,
            keyProperty = "id"
    )
    int registerAccount(RegisterAccountMapperParam param);
}
