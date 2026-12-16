package com.single.snsanimal.stage;

import com.single.snsanimal.admin.AdminStageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf("com.single.snsanimal.SnsanimalApplicationTests#dockerRunning")
@Transactional
class StageImageStorageTest {
    @Autowired AdminStageService admin;
    @Autowired StageRepository stages;
    @Autowired StageImageStorage storage;

    @Test
    void puzzleAndRewardAreIndependent() throws Exception {
        Long id = stages.findFirstByOrderByPartNoAscStageNoAsc().orElseThrow().getId();
        var out = new ByteArrayOutputStream();
        // 무늬가 있는 불투명 그림 → 썸네일은 원본보다 작은 JPEG
        var picture = new BufferedImage(640, 240, BufferedImage.TYPE_INT_RGB);
        var random = new java.util.Random(1);
        for (int y = 0; y < 240; y++) for (int x = 0; x < 640; x++) picture.setRGB(x, y, random.nextInt(0x1000000));
        ImageIO.write(picture, "png", out);
        var files = List.of(new AdminStageService.ImageUpload(out.toByteArray(), "그림"));
        admin.replaceImages(id, files, true);
        admin.replaceImages(id, files);
        assertThat(storage.findInfos(id)).extracting(StageImageStorage.Info::getSeq).containsExactly(1);
        admin.replaceImages(id, List.of());
        assertThat(storage.findInfos(id)).isEmpty();
        assertThat(storage.findReward(id).orElseThrow().getAltText()).isEqualTo("그림");
        assertThat(storage.findContent(id, StageImage.REWARD).orElseThrow().getData()).isEqualTo(out.toByteArray());
        var preview = storage.findThumbnail(id).orElseThrow();
        assertThat(preview.getContentType()).isEqualTo("image/jpeg");
        var image = ImageIO.read(new ByteArrayInputStream(preview.getData()));
        assertThat(image.getWidth()).isEqualTo(320);
        assertThat(image.getHeight()).isEqualTo(120);
        assertThat(preview.getData().length).isLessThan(out.size());
        // 다시 저장하면 새 행 → 이미지 주소의 버전(v)이 바뀐다
        long before = storage.findReward(id).orElseThrow().getId();
        admin.replaceImages(id, files, true);
        assertThat(storage.findReward(id).orElseThrow().getId()).isNotEqualTo(before);
        admin.replaceImages(id, List.of(), true);
        assertThat(storage.findReward(id)).isEmpty();
    }
}
