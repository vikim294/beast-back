package com.vikim.beastback.user;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.Optional;

@Mapper
public interface UserMapper {

    @Select("""
            select id, phone_number, created_at
            from users u
            where id = #{id}
            """)
    Optional<UserRow> findById(Long id);
}
