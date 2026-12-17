package entity.type;

public record KeyType() implements EntityType {

    @Override
    public int typeId() {
        return 28;
    }

    @Override
    public String name() {
        return "key";
    }
}
