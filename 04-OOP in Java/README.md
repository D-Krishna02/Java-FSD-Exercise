# Chennai Ride App — Core Java 17 OOPs Engine

An in-memory ride-hailing engine for Chennai supporting **Bike**, **Auto**, **Cab Economy**, and **Cab Premium** rides, built strictly with **Java 17 (JDK only)**, `BigDecimal`-backed `Money`, a deterministic `SimulatedClock`, and a seeded `Random`.

## How to Compile and Run

### Linux / macOS
```bash
chmod +x build.sh
./build.sh
```

### Windows
```bat
build.bat
```

### Manual Commands (and generating `output.txt`)
```bash
mkdir -p out
find src -name "*.java" > sources.txt
javac --release 17 -d out @sources.txt
java -cp out com.ridehailing.app.ChennaiRideApp > output.txt
java -cp out com.ridehailing.check.SelfCheck >> output.txt
```

## Where Each OOPs Concept Is Used

| OOPs Concept | Implementation (Class & Method) |
|---|---|
| **Encapsulation** | All fields are `private` across all model/service classes. `Ride` has **no `setStatus()`**; status transitions occur only via `assignCaptain()`, `markArrived()`, `start()`, `complete()`, `markPaymentPending()`, and `cancel()`. `Customer.getRideHistory()` returns an unmodifiable list. |
| **Abstraction (abstract class)** | `User` (`getRole()`), `Vehicle` (`getType()`, `baseFare()`, `perKmRate()`, `perMinuteRate()`, `minimumFare()`, `seatCapacity()`, `averageSpeedKmph()`, `peakSpeedKmph()`), and `Cab` (`luggageCapacity()`). |
| **Abstraction (interface)** | `Payable` (`pay()`, `method()`, `status()`, `resultMessage()`) and `Notifier` (`notify()`, `handles()`). |
| **Hierarchical inheritance** | `User → Customer`, `User → Captain`; `Vehicle → Bike`, `Vehicle → Auto`, `Vehicle → Cab`. |
| **Multilevel inheritance** | `Vehicle → Cab → CabEconomy` and `Vehicle → Cab → CabPremium`. |
| **Runtime polymorphism** | `Vehicle.calculateBaseFare(double, long)` is a single `final` template method that calls overridden rate methods (`baseFare()`, `perKmRate()`, `perMinuteRate()`, `minimumFare()`). |
| **Dynamic dispatch** | `PaymentService.processPayment()` calls `payable.pay(amount)` without checking `instanceof`; `RideService.notifyUser()` loops over `List<Notifier>` without checking concrete notifier classes. |
| **Method overloading** | Chained constructors (`this(...)`) in `Vehicle`, `Captain`, `Customer`; three overloaded `RideService.bookRide(...)` methods; `Money.of(long / String / BigDecimal)`. |
| **Composition** | `Captain` **has-a** `final Vehicle` (required at construction, never null). |
| **Aggregation** | `Ride` references a `Customer` and a `Captain` (`RideRequest` & `Ride`). |
| **Immutability / value object** | `Money`, `Location`, `FareEstimate`, `FareReceipt`, `OutstandingFee`, `TimelineEntry`, `RideRequest` (`final` classes with `final` fields and no mutators). |
| **Enums with fields & methods** | `VehicleType` (`canCarry()`), `RideStatus` (`canBeCancelled()`, `isActive()`), `CaptainStatus` (`canReceiveOffers()`), `PaymentMethod`, `PaymentStatus`, `CancellationReason` (with nested `Party` enum and `isAllowedFor()`). |
| **`static` members** | Auto-increment ID counters (`Customer.nextId`, `Captain.nextId`, `Ride.nextId`), `Money.ZERO`, `FareReceipt.GST_PERCENT`, `EarningsService.COMMISSION_PERCENT`, `Captain.CASH_DUES_LIMIT`, `EarningsService.DayEarnings` (static nested class). |
| **`final` keyword** | `final` classes (`Money`, `Location`, `Bike`, `Auto`, `CabEconomy`, `CabPremium`, `FareReceipt`), `final` methods (`Vehicle.calculateBaseFare()`, `User.moveTo()`, `User.equals()`, `User.hashCode()`), `final` fields (`Captain.vehicle`, `Vehicle.registrationNumber`). |
| **`equals()` / `hashCode()` / `toString()`** | Entity equality by `id` (`User`, `Ride`), registration equality (`Vehicle`), and value equality (`Money` by `BigDecimal` value, `Location` by coordinates only). |
| **Custom exceptions** | Checked `RideHailingException` hierarchy (`InvalidBookingException`, `OutOfServiceAreaException`, `ActiveRideExistsException`, `PaymentPendingException`, `NoCaptainAvailableException`, `CaptainNotEligibleException`, `CaptainBusyException`, `InvalidRideStatusException`, `InvalidOtpException`, `InsufficientWalletBalanceException`). |
| **Bonus (Open/Closed Principle)** | `WhatsAppNotifier` added to `notifiers` list in `ChennaiRideApp` without modifying a single line of `RideService`. |

## Checked vs. Unchecked Exception Design

- **Checked (`RideHailingException` and subclasses):** Represent **expected business/domain outcomes** that callers must handle gracefully in UI/service orchestration (e.g., no captain available, insufficient wallet balance, invalid OTP, booking while a ride is active or payment is pending, outside Chennai Metro).
- **Unchecked (`IllegalArgumentException` / `IllegalStateException`):** Represent **programming errors or invariant violations** (e.g., negative `Money`, malformed TN number plate, blank name, arriving before ETA / "no teleporting", changing destination twice, or reusing a single-use `Payable` object).
