package com.elyscard.profiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.elyscard.identity.UserSummary;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Photo et documents, avec un vrai serveur S3 (S3Mock) : les fichiers sont relus via leurs URLs pré-signées.
 */
class ProfileMediaIT extends ProfileApiTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UserSummary owner;
    private UUID profileId;

    @BeforeEach
    void createProfile() throws Exception {
        owner = createActiveUser();
        profileId = createProfileId(owner);
    }

    @Test
    void uploadsAPhotoReadableThroughAPresignedUrl() throws Exception {
        byte[] image = png();

        JsonNode photo = readJson(uploadPhoto("photo.png", "image/png", image)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andExpect(jsonPath("$.sizeBytes").value(image.length))
                .andReturn().getResponse().getContentAsString());

        HttpResponse<byte[]> download = fetch(photo.get("url").asText());
        assertThat(download.statusCode()).isEqualTo(200);
        assertThat(download.body()).isEqualTo(image);
        assertThat(download.headers().firstValue("Content-Type")).contains("image/png");
        mockMvc.perform(get("/api/v1/profiles/{id}", profileId).with(as(owner)))
                .andExpect(jsonPath("$.photo.id").value(photo.get("id").asText()));
        mockMvc.perform(get("/api/v1/profiles").with(as(owner)))
                .andExpect(jsonPath("$.content[0].photoUrl").exists());
    }

    @Test
    void replacingThePhotoDeletesThePreviousFile() throws Exception {
        JsonNode first = readJson(uploadPhoto("a.png", "image/png", png()).andReturn().getResponse().getContentAsString());
        JsonNode second = readJson(uploadPhoto("b.png", "image/png", png()).andReturn().getResponse().getContentAsString());

        assertThat(fetch(first.get("url").asText()).statusCode()).isEqualTo(404);
        assertThat(fetch(second.get("url").asText()).statusCode()).isEqualTo(200);
        assertThat(mediaStatus(first.get("id").asText())).isEqualTo("DELETED");

        mockMvc.perform(delete("/api/v1/profiles/{id}/photo", profileId).with(as(owner)))
                .andExpect(status().isNoContent());
        assertThat(fetch(second.get("url").asText()).statusCode()).isEqualTo(404);
        mockMvc.perform(get("/api/v1/profiles/{id}", profileId).with(as(owner)))
                .andExpect(jsonPath("$.photo").doesNotExist());
        mockMvc.perform(delete("/api/v1/profiles/{id}/photo", profileId).with(as(owner)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));
    }

    @Test
    void photoTypeIsCheckedOnContentNotOnNameOrDeclaredType() throws Exception {
        uploadPhoto("photo.png", "image/png", "<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));
        uploadPhoto("photo.png", "image/png", pdf())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));
        uploadPhoto("photo.png", "image/png", new byte[0])
                .andExpect(jsonPath("$.code").value("EMPTY_FILE"));

        byte[] tooLarge = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(png(), 0, tooLarge, 0, 8);
        uploadPhoto("big.png", "image/png", tooLarge).andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from profile_media where profile_id = ?", Integer.class, profileId)).isZero();
    }

    @Test
    void managesProfessionalDocuments() throws Exception {
        byte[] content = pdf();

        JsonNode document = readJson(uploadDocument("CV Awa Diop.pdf", content, null, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("CV_Awa_Diop.pdf"))
                .andExpect(jsonPath("$.filename").value("CV_Awa_Diop.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.visibility").value("PUBLIC"))
                .andReturn().getResponse().getContentAsString());

        HttpResponse<byte[]> download = fetch(document.get("url").asText());
        assertThat(download.body()).isEqualTo(content);
        assertThat(download.headers().firstValue("Content-Disposition"))
                .contains("attachment; filename=\"CV_Awa_Diop.pdf\"");

        String documentId = document.get("id").asText();
        mockMvc.perform(put("/api/v1/profiles/{id}/documents/{doc}", profileId, documentId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Curriculum vitae", "visibility", "PRIVATE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Curriculum vitae"))
                .andExpect(jsonPath("$.visibility").value("PRIVATE"));
        mockMvc.perform(get("/api/v1/profiles/{id}", profileId).with(as(owner)))
                .andExpect(jsonPath("$.documents", hasSize(1)));

        mockMvc.perform(delete("/api/v1/profiles/{id}/documents/{doc}", profileId, documentId).with(as(owner)))
                .andExpect(status().isNoContent());
        assertThat(fetch(document.get("url").asText()).statusCode()).isEqualTo(404);
        assertThat(mediaStatus(documentId)).isEqualTo("DELETED");
        mockMvc.perform(get("/api/v1/profiles/{id}", profileId).with(as(owner)))
                .andExpect(jsonPath("$.documents", hasSize(0)));
    }

    @Test
    void documentsMustBePdfAndAreLimitedInNumber() throws Exception {
        uploadDocument("cv.pdf", png(), null, null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));

        for (int i = 0; i < 10; i++) {
            uploadDocument("doc" + i + ".pdf", pdf(), "Document " + i, "PRIVATE").andExpect(status().isCreated());
        }
        uploadDocument("onze.pdf", pdf(), null, null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TOO_MANY_DOCUMENTS"));
    }

    private ResultActions uploadPhoto(String filename, String contentType, byte[] content) throws Exception {
        return mockMvc.perform(multipart(HttpMethod.PUT, "/api/v1/profiles/{id}/photo", profileId)
                .file(new MockMultipartFile("file", filename, contentType, content))
                .with(as(owner)));
    }

    private ResultActions uploadDocument(String filename, byte[] content, String title, String visibility)
            throws Exception {
        var request = multipart("/api/v1/profiles/{id}/documents", profileId)
                .file(new MockMultipartFile("file", filename, "application/pdf", content));
        if (title != null) {
            request.param("title", title);
        }
        if (visibility != null) {
            request.param("visibility", visibility);
        }
        return mockMvc.perform(request.with(as(owner)));
    }

    private String mediaStatus(String mediaId) {
        return jdbcTemplate.queryForObject("select status from profile_media where id = ?::uuid", String.class, mediaId);
    }
}
