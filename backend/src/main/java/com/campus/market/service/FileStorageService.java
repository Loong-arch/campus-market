package com.campus.market.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.campus.market.common.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;

/**
 * 文件存储服务
 * 将上传文件保存到本地磁盘，返回可访问 URL，供图片上传等场景复用
 */

/**UUID ⽣成唯⼀⽂件名 → 按 subDir 建⽬录（如 merchant/license、product）→ transferTo
 落盘 → 返回 /upload/xxx URL**/

@Slf4j
@Service
public class FileStorageService {

    /** 文件上传根路径（对应 application.yml 的 file.upload.path） */
    @Value("${file.upload.path}")
    private String uploadPath;

    /**
     * 保存上传文件
     * @param file   上传文件
     * @param subDir 子目录（如 merchant/license、product）
     * @return 可访问 URL（/upload/xxx）
     */
    public String save(MultipartFile file, String subDir) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请上传图片");
        }
        // 唯一文件名：UUID + 原扩展名
        String ext = FileUtil.extName(file.getOriginalFilename());
        String fileName = IdUtil.fastSimpleUUID() + "." + ext;
        String relativePath = subDir + "/" + fileName;
        File dest = new File(uploadPath + relativePath);
        try {
            FileUtil.mkParentDirs(dest); // 自动创建父目录
            file.transferTo(dest);
        } catch (IOException e) {
            log.error("文件上传失败", e);
            throw new BusinessException("文件上传失败");
        }
        return "/upload/" + relativePath;
    }
}
