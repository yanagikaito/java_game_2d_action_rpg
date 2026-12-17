package entity.type;

public record PotType() implements EntityType {

    @Override
    public int typeId() {
        return 25;
    }

    @Override
    public String name() {
        return "pot";
    }
}