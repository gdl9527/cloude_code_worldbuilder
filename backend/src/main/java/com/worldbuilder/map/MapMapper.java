package com.worldbuilder.map;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MapMapper {

    int insert(Map map);

    Optional<Map> findById(@Param("id") long id);

    Optional<Map> findByIdAndWorldId(@Param("id") long id, @Param("worldId") long worldId);

    /** Maps with their image dimensions via a LEFT JOIN on uploads. */
    List<Map> findAllByWorldId(@Param("worldId") long worldId);

    int update(Map map);

    int deleteById(@Param("id") long id);

    List<Map> searchByWorldId(@Param("worldId") long worldId, @Param("pattern") String pattern);
}
