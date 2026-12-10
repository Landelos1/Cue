package com.land.cue.service;

import com.land.cue.dto.Result;
import org.springframework.web.multipart.MultipartFile;

public interface UploadService {

    /** 上传 JPG、PNG 图片，返回 OSS 访问地址。 */
    Result<String> uploadImage(MultipartFile file);
}
