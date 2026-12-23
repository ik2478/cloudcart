package com.example.cloudcart.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.cloudcart.dto.ProductRequest;
import com.example.cloudcart.model.Product;
import com.example.cloudcart.repository.ProductRepository;

/** Unit tests for {@link ProductService}; DynamoDB and S3 are mocked, so no emulator is needed. */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    ProductRepository repository;

    @Mock
    ImageStorage images;

    @InjectMocks
    ProductService service;

    private static Product product(String id, String category) {
        Product p = new Product();
        p.setId(id);
        p.setName("Name " + id);
        p.setCategory(category);
        p.setPrice(new BigDecimal("9.99"));
        p.setStock(1);
        return p;
    }

    private static ProductRequest request() {
        return new ProductRequest("  Mug  ", "  A ceramic mug  ", "  Kitchen  ", new BigDecimal("12.50"), 7);
    }

    @Nested
    class List_ {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = "   ")
        void returnsEverythingWithoutACategory(String category) {
            List<Product> all = List.of(product("1", "Books"), product("2", "Kitchen"));
            when(repository.findAll()).thenReturn(all);

            assertThat(service.list(category)).isEqualTo(all);
        }

        @Test
        void filtersByCategoryIgnoringCase() {
            Product kitchen = product("2", "Kitchen");
            when(repository.findAll()).thenReturn(List.of(product("1", "Books"), kitchen, product("3", null)));

            assertThat(service.list("kitchen")).containsExactly(kitchen);
        }
    }

    @Nested
    class Get {

        @Test
        void returnsTheProduct() {
            Product p = product("1", "Books");
            when(repository.findById("1")).thenReturn(Optional.of(p));

            assertThat(service.get("1")).isSameAs(p);
        }

        @Test
        void throwsWhenMissing() {
            when(repository.findById("x")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.get("x"))
                    .isInstanceOf(NotFoundException.class)
                    .hasMessage("Product not found: x");
        }
    }

    @Nested
    class Create {

        @Test
        void assignsIdAndTimestampAndTrimsFields() {
            when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            Instant before = Instant.now();

            Product p = service.create(request());

            assertThat(p.getId()).isNotBlank();
            assertThat(Instant.parse(p.getCreatedAt())).isBetween(before, Instant.now());
            assertThat(p.getName()).isEqualTo("Mug");
            assertThat(p.getDescription()).isEqualTo("A ceramic mug");
            assertThat(p.getCategory()).isEqualTo("Kitchen");
            assertThat(p.getPrice()).isEqualByComparingTo("12.50");
            assertThat(p.getStock()).isEqualTo(7);
            verify(repository).save(p);
        }

        @Test
        void allowsANullDescription() {
            when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            Product p = service.create(new ProductRequest("Mug", null, "Kitchen", BigDecimal.ONE, 0));

            assertThat(p.getDescription()).isNull();
        }

        @Test
        void givesEachProductADifferentId() {
            when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            assertThat(service.create(request()).getId()).isNotEqualTo(service.create(request()).getId());
        }
    }

    @Nested
    class Update {

        @Test
        void appliesTheRequestButKeepsIdentityAndImage() {
            Product existing = product("1", "Books");
            existing.setCreatedAt("2026-01-01T00:00:00Z");
            existing.setImageKey("products/1/a.png");
            when(repository.findById("1")).thenReturn(Optional.of(existing));
            when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            Product p = service.update("1", request());

            assertThat(p.getId()).isEqualTo("1");
            assertThat(p.getCreatedAt()).isEqualTo("2026-01-01T00:00:00Z");
            assertThat(p.getImageKey()).isEqualTo("products/1/a.png");
            assertThat(p.getName()).isEqualTo("Mug");
            assertThat(p.getCategory()).isEqualTo("Kitchen");
        }

        @Test
        void throwsWhenMissingAndSavesNothing() {
            when(repository.findById("x")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.update("x", request())).isInstanceOf(NotFoundException.class);
            verify(repository, never()).save(any());
        }
    }

    @Nested
    class Delete {

        @Test
        void deletesTheImageAndTheItem() {
            Product p = product("1", "Books");
            p.setImageKey("products/1/a.png");
            when(repository.findById("1")).thenReturn(Optional.of(p));

            service.delete("1");

            verify(images).delete("products/1/a.png");
            verify(repository).deleteById("1");
        }

        @Test
        void skipsS3WhenThereIsNoImage() {
            when(repository.findById("1")).thenReturn(Optional.of(product("1", "Books")));

            service.delete("1");

            verifyNoInteractions(images);
            verify(repository).deleteById("1");
        }

        @Test
        void throwsWhenMissing() {
            when(repository.findById("x")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.delete("x")).isInstanceOf(NotFoundException.class);
            verify(repository, never()).deleteById(anyString());
            verifyNoInteractions(images);
        }
    }

    @Nested
    class AttachImage {

        private final byte[] bytes = {1, 2, 3};

        @Test
        void uploadsAndRecordsTheImage() {
            Product p = product("1", "Books");
            when(repository.findById("1")).thenReturn(Optional.of(p));

            Product result = service.attachImage("1", bytes, "image/png");

            ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
            verify(images).put(key.capture(), eq(bytes), eq("image/png"));
            assertThat(key.getValue()).matches("products/1/[0-9a-f-]{36}\\.png");
            assertThat(result.getImageKey()).isEqualTo(key.getValue());
            assertThat(result.getImageContentType()).isEqualTo("image/png");
            verify(repository).save(p);
            verify(images, never()).delete(anyString());
        }

        @Test
        void deletesTheOldImageOnlyAfterSavingTheNewOne() {
            Product p = product("1", "Books");
            p.setImageKey("products/1/old.gif");
            when(repository.findById("1")).thenReturn(Optional.of(p));

            service.attachImage("1", bytes, "image/jpeg");

            InOrder order = inOrder(images, repository);
            order.verify(images).put(anyString(), eq(bytes), eq("image/jpeg"));
            order.verify(repository).save(p);
            order.verify(images).delete("products/1/old.gif");
            assertThat(p.getImageKey()).endsWith(".jpg");
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"text/plain", "application/pdf", "IMAGE/PNG"})
        void rejectsUnsupportedTypes(String contentType) {
            assertThatThrownBy(() -> service.attachImage("1", bytes, contentType))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageStartingWith("Unsupported image type");
            verifyNoInteractions(repository, images);
        }

        @Test
        void rejectsAnEmptyFile() {
            assertThatThrownBy(() -> service.attachImage("1", new byte[0], "image/png"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Image file is empty");
            verifyNoInteractions(repository, images);
        }

        @Test
        void throwsWhenTheProductIsMissing() {
            when(repository.findById("x")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.attachImage("x", bytes, "image/png"))
                    .isInstanceOf(NotFoundException.class);
            verifyNoInteractions(images);
        }
    }

    @Nested
    class Image {

        @Test
        void returnsTheStoredImage() {
            Product p = product("1", "Books");
            p.setImageKey("products/1/a.png");
            when(repository.findById("1")).thenReturn(Optional.of(p));
            ImageStorage.StoredImage stored = new ImageStorage.StoredImage(new byte[] {9}, "image/png");
            when(images.get("products/1/a.png")).thenReturn(stored);

            assertThat(service.image("1")).isSameAs(stored);
        }

        @Test
        void throwsWhenTheProductHasNoImage() {
            when(repository.findById("1")).thenReturn(Optional.of(product("1", "Books")));

            assertThatThrownBy(() -> service.image("1"))
                    .isInstanceOf(NotFoundException.class)
                    .hasMessage("Product has no image: 1");
            verifyNoInteractions(images);
        }
    }
}
