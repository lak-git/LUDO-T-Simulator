# LUDO-T Simulator

A zero-interaction simulation of the LUDO-T Ludo variant.

## Package layout

```
com.ludot
├── config
│   ├── constant
│   └── enums
├── controller
├── model
│   ├── board
│   │   └── cell
│   ├── effect
│   ├── piece
│   ├── player
│   │   ├── action
│   │   ├── rule
│   │   └── strategy
│   └── position
├── service
│   └── result
├── utils
│   └── random
└── view
    └── observer
```

## App Workflow

| Command | What it does |
|---|---|
| `mvn compile` | Compile the sources |
| `mvn exec:java` | Run the simulator from source |
| `mvn test` | Run the unit tests |
| `mvn package` then `java -jar target/ludo-t-simulator-1.0-SNAPSHOT.jar --seed <seed>` | Build and run the executable jar |
| `mvn clean` | Remove build output |

## Notes

- `constants` holds every enum and magic number used across layers.
- `App` is the composition root only; it must never contain domain/game logic.
