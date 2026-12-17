package entity.type;

public record InfernoRockType() implements EntityType {

    @Override
    public int typeId() {
        return 10;
    }

    @Override
    public String name() {
        return "inferno_rock";
    }
}