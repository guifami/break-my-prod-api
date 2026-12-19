package io.breakmyprod.lab.adapter.in.rest;

import io.breakmyprod.lab.application.port.in.BreakShopUseCase;
import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(LabController.PATH)
public class LabController {

    static final String PATH = "/internal";

    private final BreakShopUseCase shop;

    public LabController(BreakShopUseCase shop) {
        this.shop = shop;
    }

    @PostMapping("/faults/{type}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void inject(@PathVariable FaultType type) {
        shop.inject(type);
    }

    @PostMapping("/mitigations/{action}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void mitigate(@PathVariable MitigationAction action) {
        shop.mitigate(action);
    }

    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset() {
        shop.reset();
    }
}
