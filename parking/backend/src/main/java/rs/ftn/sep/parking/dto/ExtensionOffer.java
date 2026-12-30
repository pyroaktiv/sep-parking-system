package rs.ftn.sep.parking.dto;

import rs.ftn.sep.parking.model.UnitKind;

public record ExtensionOffer(UnitKind unitKind, int minutes, long amount, String currency) {
}
