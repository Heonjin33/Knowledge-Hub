package org.example.knowledgehub.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.model.COSObject;
import com.qcloud.cos.model.COSObjectInputStream;
import com.qcloud.cos.model.CannedAccessControlList;
import com.qcloud.cos.model.PutObjectRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.http.client.methods.HttpGet;
import org.apache.ibatis.session.SqlSessionFactory;
import org.example.knowledgehub.config.CosConfig;
import org.example.knowledgehub.config.JacksonConfig;
import org.example.knowledgehub.controller.CommunityPostController;
import org.example.knowledgehub.controller.CommunityPostImageController;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.GlobalExceptionHandler;
import org.example.knowledgehub.mapper.UserMapper;
import org.example.knowledgehub.mapper.community.CommunityPostCommentMapper;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.service.UserService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.annotation.MapperScan;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "COMMUNITY_TEST_JDBC_URL", matches = ".+")
@SpringJUnitConfig(CommunityV3ApiTest.TestConfig.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CommunityV3ApiTest {
    private static final String POSTS = "/community/posts";
    private static final String UPLOAD = "/file/upload/community-image";
    private static final String COS_BUCKET = "test-shared-bucket";
    private static final byte[] WEBP = Base64.getDecoder().decode(
            "UklGRjoAAABXRUJQVlA4IC4AAACQAQCdASoCAAIAAUAmJaACdLoAA5gA/vtV4/+lwf/S4P/pcH/pcH8bss4bpAAA");
    private static final User AUTHOR = User.builder().id(101L).nickname("小林").role("student").build();
    private static final User READER = User.builder().id(102L).nickname("小周").role("student").build();

    @Autowired
    private DataSource dataSource;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private CommunityPostController posts;
    @Autowired
    private CommunityPostImageController images;
    @Autowired
    private CommunityPostImageService imageService;

    private MockMvc mvc;

    @BeforeAll
    void bootstrap() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.getCatalog()).startsWith("community_v3_test_");
            for (String name : new String[]{"001_create_community_post", "002_add_community_interactions",
                    "003_drop_community_post_view", "004_community_v3"}) {
                ScriptUtils.executeSqlScript(connection, new FileSystemResource("sql/community/" + name + ".sql"));
            }
        }
        mvc = MockMvcBuilders.standaloneSetup(posts, images)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new ByteArrayHttpMessageConverter(), new MappingJackson2HttpMessageConverter(json))
                .build();
    }

    @Test
    void articleStoresSourceAndMaintainsPrivateAttachments() throws Exception {
        mvc.perform(multipart(UPLOAD).session(session(AUTHOR))).andExpect(jsonPath("$.code").value(40000));
        mvc.perform(multipart(UPLOAD).file(new MockMultipartFile("file", "spoof.png", "image/png",
                        new byte[]{1, 2, 3})).session(session(AUTHOR)))
                .andExpect(jsonPath("$.code").value(40020));
        mvc.perform(multipart(UPLOAD).file(new MockMultipartFile("file", "large.png", "image/png",
                        new byte[5 * 1024 * 1024 + 1])).session(session(AUTHOR)))
                .andExpect(jsonPath("$.code").value(40021));

        JsonNode uploaded = successful(mvc.perform(multipart(UPLOAD)
                .file(new MockMultipartFile("file", "different-suffix.png", "image/png", WEBP))
                .session(session(AUTHOR))));
        String imageUrl = uploaded.path("url").asText();
        String mediaPath = imageUrl.substring("/api".length());
        mvc.perform(get(mediaPath)).andExpect(status().isUnauthorized());
        mvc.perform(get(mediaPath).session(session(READER))).andExpect(status().isNotFound());
        mvc.perform(get(mediaPath).session(session(AUTHOR))).andExpect(status().isOk())
                .andExpect(content().contentType("image/webp")).andExpect(content().bytes(WEBP))
                .andExpect(header().string("Cache-Control", "no-store, private"));

        String source = "## 标题\n\n正文  \n\n![插图][one]\n\n[one]: " + imageUrl
                + "\n\n```markdown\n![示例](https://example.com/ignored.png)\n```\n";
        mvc.perform(post(POSTS).session(session(READER)).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("contentFormat", "MARKDOWN", "title", "无权引用", "content", source))))
                .andExpect(jsonPath("$.code").value(40000));
        mvc.perform(post(POSTS).session(session(AUTHOR)).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("contentFormat", "MARKDOWN", "title", "非法图",
                                "content", "<div>\n![外部](/other.png)\n</div>"))))
                .andExpect(jsonPath("$.code").value(40000));
        mvc.perform(post(POSTS).session(session(AUTHOR)).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("contentFormat", "MARKDOWN", "title", "插图超限",
                                "content", ("![图](" + imageUrl + ")\n").repeat(21)))))
                .andExpect(jsonPath("$.code").value(40000));

        JsonNode article = createArticle("读书笔记", source);
        String postId = article.path("id").asText();
        assertThat(article.path("content").asText()).isEqualTo(source);
        assertThat(article.path("summary").asText()).isEqualTo("标题 正文");
        assertThat(article.path("contentFormat").asText()).isEqualTo("MARKDOWN");
        mvc.perform(get(mediaPath).session(session(READER))).andExpect(status().isOk());

        mvc.perform(post(POSTS).session(session(AUTHOR)).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("contentFormat", "MARKDOWN", "title", "重用图片", "content", source))))
                .andExpect(jsonPath("$.code").value(40000));
        mvc.perform(get(POSTS + "/" + postId).session(session(READER)))
                .andExpect(jsonPath("$.data.content").value(source)).andExpect(jsonPath("$.data.canEdit").value(false));

        mvc.perform(put(POSTS + "/" + postId).session(session(AUTHOR)).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("title", "改标题", "content", "    代码块\n"))))
                .andExpect(jsonPath("$.code").value(0)).andExpect(jsonPath("$.data.summary").value("改标题"))
                .andExpect(jsonPath("$.data.content").value("    代码块\n"))
                .andExpect(jsonPath("$.data.createTime").value(article.path("createTime").asText()));
        mvc.perform(get(mediaPath).session(session(AUTHOR))).andExpect(status().isNotFound());

        String imageId = uploaded.path("imageId").asText();
        jdbc.update("UPDATE community_post_image SET expire_time = CURRENT_TIMESTAMP - INTERVAL 1 MINUTE WHERE id = ?",
                imageId);
        imageService.cleanExpired();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM community_post_image WHERE id = ?", Long.class, imageId))
                .isZero();
        mvc.perform(delete(POSTS + "/" + postId).session(session(AUTHOR))).andExpect(jsonPath("$.data").value(true));
        mvc.perform(get(POSTS + "/" + postId).session(session(READER))).andExpect(jsonPath("$.code").value(40400));
    }

    @Test
    void articleLengthUsesUnicodeCodePoints() throws Exception {
        String title = "😀".repeat(100);
        String source = "😀".repeat(20_000);
        JsonNode article = createArticle(title, source);
        assertThat(article.path("title").asText()).isEqualTo(title);
        assertThat(article.path("content").asText()).isEqualTo(source);
        assertThat(article.path("summary").asText()).isEqualTo("😀".repeat(200));
        mvc.perform(put(POSTS + "/" + article.path("id").asText()).session(session(AUTHOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("title", title, "content", source + "😀"))))
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    void latestAndHotExposeTheSamePreviewAndCommentLikesAreIdempotent() throws Exception {
        mvc.perform(post(POSTS).session(session(AUTHOR)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"legacy\", \"contentFormat\":null}"))
                .andExpect(jsonPath("$.code").value(40000));
        String postId = successful(mvc.perform(post(POSTS).session(session(AUTHOR))
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"旧短动态\"}"))).path("id").asText();
        mvc.perform(put(POSTS + "/" + postId + "/like").session(session(READER)))
                .andExpect(jsonPath("$.data.likeCount").value("1"));
        mvc.perform(post(POSTS + "/" + postId + "/views").session(session(READER)))
                .andExpect(jsonPath("$.data.viewCount").value("1"));
        String path = POSTS + "/" + postId + "/comments";
        String first = addComment(path, "最早");
        String second = addComment(path, "其次");
        String latest = addComment(path, "最新");
        // 人工固定发布时间，覆盖同秒的雪花 ID 排序和跨时间排序。
        jdbc.update("UPDATE community_post_comment SET create_time = '2025-01-01 12:00:00' WHERE id IN (?, ?)",
                first, second);
        jdbc.update("UPDATE community_post_comment SET create_time = '2025-01-02 12:00:00' WHERE id = ?", latest);
        String likePath = path + "/" + second + "/like";
        try (var executor = Executors.newFixedThreadPool(2)) {
            var requests = java.util.List.of(
                    executor.submit(() -> successful(mvc.perform(put(likePath).session(session(READER))))),
                    executor.submit(() -> successful(mvc.perform(put(likePath).session(session(READER))))));
            for (var request : requests) {
                assertThat(request.get(10, TimeUnit.SECONDS).path("likeCount").asText()).isEqualTo("1");
            }
        }
        mvc.perform(get(path).param("sort", "latest").param("pageSize", "1").session(session(READER)))
                .andExpect(jsonPath("$.data.records[0].id").value(latest))
                .andExpect(jsonPath("$.data.size").value("1")).andExpect(jsonPath("$.data.topComment.id").value(second));
        mvc.perform(get(path).param("sort", "hot").session(session(READER)))
                .andExpect(jsonPath("$.data.records[0].id").value(second))
                .andExpect(jsonPath("$.data.records[0].likedByMe").value(true));
        mvc.perform(get(path).param("sort", "hot").session(session(AUTHOR)))
                .andExpect(jsonPath("$.data.records[0].likedByMe").value(false));
        assertThat(successful(mvc.perform(get(POSTS).session(session(AUTHOR)))).path("records"))
                .anySatisfy(item -> {
                    assertThat(item.path("id").asText()).isEqualTo(postId);
                    assertThat(item.path("summary").asText()).isEqualTo("旧短动态");
                    assertThat(item.path("topComment").path("id").asText()).isEqualTo(second);
                    assertThat(item.path("likeCount").asText()).isEqualTo("1");
                    assertThat(item.path("viewCount").asText()).isEqualTo("1");
                    assertThat(item.has("content")).isFalse();
                });
        mvc.perform(delete(likePath).session(session(READER)))
                .andExpect(jsonPath("$.data.likeCount").value("0"));
        mvc.perform(delete(likePath).session(session(READER)))
                .andExpect(jsonPath("$.data.likedByMe").value(false));
        mvc.perform(get(path).param("sort", "hot").param("pageNum", "99").session(session(READER)))
                .andExpect(jsonPath("$.data.records").isEmpty())
                .andExpect(jsonPath("$.data.topComment.id").value(first));
        mvc.perform(get(path).param("sort", "invalid").session(session(READER)))
                .andExpect(jsonPath("$.code").value(40000));
        mvc.perform(delete(path + "/" + first).session(session(AUTHOR)))
                .andExpect(jsonPath("$.data.commentCount").value("2"));
        mvc.perform(put(path + "/" + first + "/like").session(session(READER)))
                .andExpect(jsonPath("$.code").value(40400));
    }

    private JsonNode createArticle(String title, String source) throws Exception {
        return successful(mvc.perform(post(POSTS).session(session(AUTHOR)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("contentFormat", "MARKDOWN", "title", title, "content", source)))));
    }

    private String addComment(String path, String text) throws Exception {
        return successful(mvc.perform(post(path).session(session(AUTHOR)).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("content", text))))
                .andExpect(jsonPath("$.data.comment.likeCount").value("0"))).path("comment").path("id").asText();
    }

    private JsonNode successful(ResultActions result) throws Exception {
        return json.readTree(result.andExpect(jsonPath("$.code").value(0)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8)).path("data");
    }

    private static MockHttpSession session(User actor) {
        var session = new MockHttpSession();
        session.setAttribute("actor", actor);
        return session;
    }

    @Configuration
    @EnableTransactionManagement
    @MapperScan(basePackageClasses = CommunityPostCommentMapper.class)
    @Import({CommunityPostServiceImpl.class, CommunityPostImageService.class,
            CommunityPostController.class, CommunityPostImageController.class})
    static class TestConfig {
        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(Objects.requireNonNull(System.getenv("COMMUNITY_TEST_JDBC_URL")), "root", "");
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            var factory = new MybatisSqlSessionFactoryBean();
            var configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            configuration.addMapper(UserMapper.class);
            factory.setConfiguration(configuration);
            factory.setDataSource(dataSource);
            return factory.getObject();
        }

        @Bean
        DataSourceTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }

        @Bean
        ObjectMapper objectMapper() {
            var builder = Jackson2ObjectMapperBuilder.json().featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
            new JacksonConfig().jackson2ObjectMapperBuilderCustomizer().customize(builder);
            return builder.build();
        }

        @Bean
        UserService userService() {
            UserService users = mock(UserService.class);
            when(users.getLoginUser(any())).thenAnswer(invocation -> {
                HttpServletRequest request = invocation.getArgument(0);
                var session = request.getSession(false);
                if (session == null) {
                    throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
                }
                return session.getAttribute("actor");
            });
            when(users.list(ArgumentMatchers.<Wrapper<User>>any())).thenReturn(java.util.List.of(AUTHOR, READER));
            return users;
        }

        @Bean
        CosConfig cosConfig() {
            var config = new CosConfig();
            config.setBucket(COS_BUCKET);
            return config;
        }

        @Bean
        COSClient cosClient() {
            COSClient cos = mock(COSClient.class);
            var objects = new ConcurrentHashMap<String, byte[]>();
            when(cos.putObject(any(PutObjectRequest.class))).thenAnswer(invocation -> {
                PutObjectRequest request = invocation.getArgument(0);
                assertThat(request.getBucketName()).isEqualTo(COS_BUCKET);
                assertThat(request.getCannedAcl()).isEqualTo(CannedAccessControlList.Private);
                objects.put(request.getKey(), request.getInputStream().readAllBytes());
                return null;
            });
            when(cos.getObject(eq(COS_BUCKET), anyString())).thenAnswer(invocation -> {
                var object = new COSObject();
                var bytes = objects.get(invocation.getArgument(1, String.class));
                object.setObjectContent(new COSObjectInputStream(new ByteArrayInputStream(bytes), new HttpGet()));
                return object;
            });
            org.mockito.Mockito.doAnswer(invocation -> {
                assertThat(invocation.getArgument(0, String.class)).isEqualTo(COS_BUCKET);
                objects.remove(invocation.getArgument(1, String.class));
                return null;
            }).when(cos).deleteObject(anyString(), anyString());
            return cos;
        }
    }
}
