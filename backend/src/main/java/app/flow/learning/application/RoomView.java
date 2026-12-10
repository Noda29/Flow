package app.flow.learning.application;

import app.flow.learning.domain.Room;

public record RoomView(Long id, String code, Integer capacity) {

    public static RoomView of(Room room) {
        return new RoomView(room.getId(), room.getCode(), room.getCapacity());
    }
}
