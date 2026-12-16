package com.maggu.maggu.place.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.maggu.maggu.global.entity.enums.Provider;
import com.maggu.maggu.global.exception.BusinessException;
import com.maggu.maggu.global.exception.ErrorCode;
import com.maggu.maggu.global.security.CustomUserDetails;
import com.maggu.maggu.global.security.jwt.JwtAuthenticationFilter;
import com.maggu.maggu.place.dto.request.PlaceFolderCreateRequest;
import com.maggu.maggu.place.dto.request.PlaceFoldersDeleteRequest;
import com.maggu.maggu.place.dto.response.PlaceDeleteResponse;
import com.maggu.maggu.place.dto.response.PlaceFolderCreateResponse;
import com.maggu.maggu.place.dto.response.PlaceFolderResponse;
import com.maggu.maggu.place.service.PlaceFolderService;
import com.maggu.maggu.user.entity.AppUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.stream.LongStream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PlaceFolderController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class PlaceFolderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PlaceFolderService placeFolderService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("GET /api/v1/my-places/folders")
    class GetPlaceFolders {

        @Test
        @DisplayName("인증된 유저면 200과 함께 장소 스크랩 폴더 목록을 반환한다")
        void returnsPlaceFolders() throws Exception {
            authenticateAs(appUser(1L, "나그네"));
            given(placeFolderService.getPlaceFolders(any())).willReturn(List.of(
                    PlaceFolderResponse.builder()
                            .placeFolderId(1L)
                            .name("내 장소")
                            .icon("❤️")
                            .isDefault(true)
                            .build(),
                    PlaceFolderResponse.builder()
                            .placeFolderId(2L)
                            .name("가보고 싶은 곳")
                            .icon("✈️")
                            .isDefault(false)
                            .build()));

            mockMvc.perform(get("/api/v1/my-places/folders"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data[0].placeFolderId").value(1))
                    .andExpect(jsonPath("$.data[0].name").value("내 장소"))
                    .andExpect(jsonPath("$.data[0].icon").value("❤️"))
                    .andExpect(jsonPath("$.data[0].isDefault").value(true))
                    .andExpect(jsonPath("$.data[1].placeFolderId").value(2))
                    .andExpect(jsonPath("$.data[1].isDefault").value(false));
        }

        @Test
        @DisplayName("폴더가 없으면 빈 배열을 반환한다")
        void returnsEmptyListWhenNoFolders() throws Exception {
            authenticateAs(appUser(1L, "나그네"));
            given(placeFolderService.getPlaceFolders(any())).willReturn(List.of());

            mockMvc.perform(get("/api/v1/my-places/folders"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data").isEmpty());
        }

        @Test
        @DisplayName("인증 정보가 없으면 401을 반환하고 서비스는 호출하지 않는다")
        void returnsUnauthorizedWhenNotAuthenticated() throws Exception {
            mockMvc.perform(get("/api/v1/my-places/folders"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("AUTH-002"));

            verifyNoInteractions(placeFolderService);
        }
    }

    @Nested
    @DisplayName("POST /api/v1/my-places/folders")
    class CreatePlaceFolder {

        @Test
        @DisplayName("정상 요청이면 생성된 폴더 정보를 반환한다")
        void createsPlaceFolder() throws Exception {
            authenticateAs(appUser(1L, "나그네"));
            given(placeFolderService.createPlaceFolder(any(), any())).willReturn(
                    PlaceFolderCreateResponse.builder()
                            .placeFolderId(10L)
                            .name("여행")
                            .icon("🐠")
                            .build());

            mockMvc.perform(post("/api/v1/my-places/folders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFolderCreateRequest("여행", "🐠"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.placeFolderId").value(10))
                    .andExpect(jsonPath("$.data.name").value("여행"))
                    .andExpect(jsonPath("$.data.icon").value("🐠"));
        }

        @Test
        @DisplayName("name이 비어 있으면 400을 반환하고 서비스는 호출하지 않는다")
        void returnsBadRequestWhenNameBlank() throws Exception {
            authenticateAs(appUser(1L, "나그네"));

            mockMvc.perform(post("/api/v1/my-places/folders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFolderCreateRequest("", "🐠"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("COMMON-001"));

            verifyNoInteractions(placeFolderService);
        }

        @Test
        @DisplayName("icon이 비어 있으면 400을 반환하고 서비스는 호출하지 않는다")
        void returnsBadRequestWhenIconBlank() throws Exception {
            authenticateAs(appUser(1L, "나그네"));

            mockMvc.perform(post("/api/v1/my-places/folders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFolderCreateRequest("여행", ""))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON-001"));

            verifyNoInteractions(placeFolderService);
        }

        @Test
        @DisplayName("name이 50자를 넘으면 400을 반환하고 서비스는 호출하지 않는다")
        void returnsBadRequestWhenNameTooLong() throws Exception {
            authenticateAs(appUser(1L, "나그네"));
            String tooLongName = "가".repeat(51);

            mockMvc.perform(post("/api/v1/my-places/folders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFolderCreateRequest(tooLongName, "🐠"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON-001"));

            verifyNoInteractions(placeFolderService);
        }

        @Test
        @DisplayName("같은 이름의 폴더가 이미 있으면 409를 반환한다")
        void returnsConflictWhenNameDuplicate() throws Exception {
            authenticateAs(appUser(1L, "나그네"));
            willThrow(new BusinessException(ErrorCode.PLACE_FOLDER_NAME_DUPLICATE))
                    .given(placeFolderService).createPlaceFolder(any(), any());

            mockMvc.perform(post("/api/v1/my-places/folders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFolderCreateRequest("여행", "🐠"))))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("PLACE-001"));
        }

        @Test
        @DisplayName("인증 정보가 없으면 401을 반환하고 서비스는 호출하지 않는다")
        void returnsUnauthorizedWhenNotAuthenticated() throws Exception {
            mockMvc.perform(post("/api/v1/my-places/folders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFolderCreateRequest("여행", "🐠"))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH-002"));

            verifyNoInteractions(placeFolderService);
        }
    }

    @Nested
    @DisplayName("POST /api/v1/my-places/folders/bulk-delete")
    class DeletePlaceFolders {

        private static final String URL = "/api/v1/my-places/folders/bulk-delete";

        @Test
        @DisplayName("정상 요청이면 요청 값을 서비스에 전달하고 삭제된 폴더 ID 목록을 반환한다")
        void deletesPlaceFolders() throws Exception {
            authenticateAs(appUser(1L, "나그네"));
            PlaceFoldersDeleteRequest request = new PlaceFoldersDeleteRequest(List.of(2L, 3L, 999L));
            given(placeFolderService.deletePlaceFolders(any(), eq(request))).willReturn(response(List.of(2L, 3L)));

            mockMvc.perform(post(URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.deletedIds.length()").value(2))
                    .andExpect(jsonPath("$.data.deletedIds[0]").value(2))
                    .andExpect(jsonPath("$.data.deletedIds[1]").value(3));
        }

        @Test
        @DisplayName("placeFolderIds가 정확히 100개면 정상 처리한다")
        void acceptsExactlyMaxSize() throws Exception {
            authenticateAs(appUser(1L, "나그네"));
            List<Long> ids = LongStream.rangeClosed(1, 100).boxed().toList();
            given(placeFolderService.deletePlaceFolders(any(), any())).willReturn(response(ids));

            mockMvc.perform(post(URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFoldersDeleteRequest(ids))))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("placeFolderIds가 100개를 넘으면 400을 반환하고 서비스는 호출하지 않는다")
        void returnsBadRequestWhenTooMany() throws Exception {
            authenticateAs(appUser(1L, "나그네"));
            List<Long> ids = LongStream.rangeClosed(1, 101).boxed().toList();

            mockMvc.perform(post(URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFoldersDeleteRequest(ids))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON-001"));

            verifyNoInteractions(placeFolderService);
        }

        @Test
        @DisplayName("placeFolderIds가 비어 있으면 400을 반환하고 서비스는 호출하지 않는다")
        void returnsBadRequestWhenEmpty() throws Exception {
            authenticateAs(appUser(1L, "나그네"));

            mockMvc.perform(post(URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"placeFolderIds\": []}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON-001"));

            verifyNoInteractions(placeFolderService);
        }

        @Test
        @DisplayName("placeFolderIds 필드가 없으면 400을 반환하고 서비스는 호출하지 않는다")
        void returnsBadRequestWhenPlaceFolderIdsMissing() throws Exception {
            authenticateAs(appUser(1L, "나그네"));

            mockMvc.perform(post(URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON-001"));

            verifyNoInteractions(placeFolderService);
        }

        @Test
        @DisplayName("placeFolderIds에 null 원소가 있으면 400을 반환하고 서비스는 호출하지 않는다")
        void returnsBadRequestWhenNullElement() throws Exception {
            authenticateAs(appUser(1L, "나그네"));

            mockMvc.perform(post(URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"placeFolderIds\": [2, null]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON-001"));

            verifyNoInteractions(placeFolderService);
        }

        @Test
        @DisplayName("기본 폴더가 포함되어 있으면 403을 반환한다")
        void returnsForbiddenWhenDefaultFolderIncluded() throws Exception {
            authenticateAs(appUser(1L, "나그네"));
            willThrow(new BusinessException(ErrorCode.PLACE_FOLDER_DEFAULT_NOT_DELETABLE))
                    .given(placeFolderService).deletePlaceFolders(any(), any());

            mockMvc.perform(post(URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFoldersDeleteRequest(List.of(1L)))))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("PLACE-005"));
        }

        @Test
        @DisplayName("인증 정보가 없으면 401을 반환하고 서비스는 호출하지 않는다")
        void returnsUnauthorizedWhenNotAuthenticated() throws Exception {
            mockMvc.perform(post(URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PlaceFoldersDeleteRequest(List.of(2L)))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH-002"));

            verifyNoInteractions(placeFolderService);
        }

        private PlaceDeleteResponse response(List<Long> deletedIds) {
            return PlaceDeleteResponse.builder().deletedIds(deletedIds).build();
        }
    }

    private void authenticateAs(AppUser user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new CustomUserDetails(user), null, List.of()));
    }

    private AppUser appUser(Long id, String nickname) {
        AppUser user = AppUser.builder()
                .provider(Provider.GOOGLE)
                .providerUserId("google-uid")
                .email("test@test.com")
                .nickname(nickname)
                .build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
