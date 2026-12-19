package com.vikim.beastback.user;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Optional;

@Mapper
public interface UserMapper {

    @Select("""
            select id, phone_number, username, gender, created_at
            from users
            where id = #{id}
            """)
    Optional<UserRow> findById(Long id);

    @Update("""
            update users
            set username = #{request.username,jdbcType=VARCHAR},
                gender = #{request.gender,jdbcType=VARCHAR}
            where id = #{id}
            """)
    void updateProfile(@Param("id") Long id, @Param("request") UpdateUserRequest request);
}
