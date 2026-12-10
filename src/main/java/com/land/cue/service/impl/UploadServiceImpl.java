package com.land.cue.service.impl;

import cn.hutool.core.util.IdUtil;
import com.aliyun.oss.ClientException;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.model.ObjectMetadata;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.config.OssProperties;
import com.land.cue.dto.Result;
import com.land.cue.service.UploadService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Iterator;

/**
 * 图片上传业务：校验文件、上传 OSS、返回访问地址。
 */
@Slf4j
@Service
public class UploadServiceImpl implements UploadService {

    // 单张图片最大 5MB，与 application.yml 中的上传限制保持一致
    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;

    @Resource
    private OSS ossClient;

    @Resource
    private OssProperties ossProperties;

    @Override
    public Result<String> uploadImage(MultipartFile file) {
        // 1. 检查文件是否为空、大小是否超限
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "请选择上传的图片");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "图片不能超过 5MB");
        }

        try {
            // 2. 根据文件内容识别格式，不直接相信文件名后缀或前端声明的类型
            String extension = readImageExtension(file);

            // 3. 按日期组织文件，用 UUID 避免同名覆盖
            // 示例：images/20261210/随机文件名.jpg
            String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
            String objectName = "images/" + date + "/"
                    + IdUtil.fastSimpleUUID() + "." + extension;

            // 4. 设置文件信息，将图片输入流上传到指定 Bucket
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(file.getSize());
            metadata.setContentType("jpg".equals(extension) ? "image/jpeg" : "image/png");

            // 自动关闭本次文件输入流；共享的 OSS 客户端由 Spring 在应用关闭时释放
            try (InputStream inputStream = file.getInputStream()) {
                ossClient.putObject(ossProperties.getBucketName(), objectName, inputStream, metadata);
            }

            // 5. 返回公开图片地址，头像等业务再通过各自接口保存该地址
            String host = URI.create(ossProperties.getEndpoint()).getHost();
            String url = "https://" + ossProperties.getBucketName() + "." + host + "/" + objectName;
            return Result.ok(url);
        } catch (IOException | OSSException | ClientException e) {
            log.error("OSS 图片上传失败", e);
            throw new BusinessException(ErrorCode.UPLOAD_FAILED);
        }
    }

    /** 使用 JDK 图片工具识别格式，统一生成 jpg 或 png 后缀。 */
    private String readImageExtension(MultipartFile file) throws IOException {
        try (InputStream inputStream = file.getInputStream();
             ImageInputStream imageInput = ImageIO.createImageInputStream(inputStream)) {
            if (imageInput == null) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "无法识别图片");
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "请上传 JPG 或 PNG 图片");
            }

            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if ("JPEG".equalsIgnoreCase(format)) {
                    return "jpg";
                }
                if ("PNG".equalsIgnoreCase(format)) {
                    return "png";
                }
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "仅支持 JPG、PNG 图片");
            } finally {
                reader.dispose();
            }
        }
    }
}
