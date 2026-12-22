package com.worldbuilder.upload;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UploadMapper {

    int insert(Upload upload);

    Optional<Upload> findByIdAndUserId(@Param("id") long id, @Param("userId") long userId);
}
