package com.mountblue.redditclone.configuration;

import com.cloudinary.Cloudinary;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class CloudinaryConfig {

    @Bean
    public Cloudinary cloudinary() {
        Map<String, Object> config = new HashMap<>();
        config.put("cloud_name", "dguto16pt");
        config.put("api_key", "724114347749261");
        config.put("api_secret", "ZpP2fstElmdRTf3TF0lnigSU_LA");

        return new Cloudinary(config);
    }
}