package io.breakmyprod.agent.infrastructure.adapter.in.rest;

import io.breakmyprod.agent.application.port.in.ObserveShopUseCase;
import io.breakmyprod.agent.infrastructure.adapter.view.ShopView;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ShopController {

    private final ObserveShopUseCase shop;

    public ShopController(ObserveShopUseCase shop) {
        this.shop = shop;
    }

    /** Answers 204 while the shop cannot be reached. */
    @GetMapping("/api/shop")
    public ResponseEntity<ShopView> latest() {
        return shop.latest().map(ShopView::of).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
