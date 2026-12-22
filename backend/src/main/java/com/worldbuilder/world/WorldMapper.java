package com.worldbuilder.world;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WorldMapper {

    int insert(World world);

    List<World> findAllByUserIdOrderByCreatedAtDescIdDesc(@Param("userId") long userId);

    Optional<World> findByIdAndUserId(@Param("id") long id, @Param("userId") long userId);

    boolean existsByIdAndUserId(@Param("id") long id, @Param("userId") long userId);

    int update(World world);

    int deleteByIdAndUserId(@Param("id") long id, @Param("userId") long userId);
}
