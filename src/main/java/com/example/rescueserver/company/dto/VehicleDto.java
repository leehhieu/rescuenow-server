package com.example.rescueserver.company.dto;

import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.company.RescueVehicleKind;
import com.example.rescueserver.company.RescueVehicleStatus;

public record VehicleDto(Long id, String plateNo, RescueVehicleKind vehicleKind, String equipment,
                         RescueVehicleStatus status) {

    public static VehicleDto from(RescueVehicle v) {
        return new VehicleDto(v.getId(), v.getPlateNo(), v.getVehicleKind(), v.getEquipment(), v.getStatus());
    }
}
