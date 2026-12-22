package com.worldbuilder.character;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CharacterMapper {

    int insert(Character character);

    Optional<Character> findById(@Param("id") long id);

    Optional<Character> findByIdAndWorldId(@Param("id") long id, @Param("worldId") long worldId);

    List<Character> findAllByWorldId(@Param("worldId") long worldId);

    List<Character> findAllByIdInAndWorldId(@Param("ids") List<Long> ids, @Param("worldId") long worldId);

    int update(Character character);

    int deleteById(@Param("id") long id);

    List<Character> searchByWorldId(@Param("worldId") long worldId, @Param("pattern") String pattern);
}
