# LC Optics Pocket

The Android version of [LC Optics Studio](https://github.com/CAMMELLO98/LCOpticsStudio): what liquid crystals, birefringent crystals and films look like under the polarizing microscope, computed on the phone, and the way back from an observed colour to thickness and birefringence.

![LC Optics Pocket](docs/immagine_evidenza.png)

I wanted something I could open in the lab without a laptop, to check quickly which colour to expect from a cell or what a droplet configuration should look like. So I ported the physics of the desktop simulator to plain Java and wrapped it in a small Android app.

## What it does

**Cell**: a liquid crystal layer between two glass plates, between polarizers. You choose material, temperature, thickness, director angle, twist (up to a 90° TN cell) and a field-induced tilt, and you get the interference colour, n_o, n_e, Δn, the retardation Γ = Δn·d, the order and the transmission at the calculation wavelength, the transmission of the whole source light, plus a 0–20 µm wedge (Michel-Lévy chart) and the transmitted spectrum.

**Droplet**: a nematic droplet in an isotropic liquid, in radial, pre-radial, bipolar or escaped radial configuration. Diameter, axis and stage rotation can be changed, and the image is recomputed in a background thread.

**Solids**: uniaxial crystals with their Sellmeier dispersion (quartz, calcite, sapphire, MgF₂, LiNbO₃, KDP, rutile) or typical values (ice, apatite, zircon, tourmaline), and sheets or films that behave like uniaxial plates (muscovite mica, gypsum, stretched PET, cellophane, adhesive tape). Thickness up to 100 µm (30 µm thin section by default), optic axis turned in the plane and tilted out of it, with the sign of the birefringence and the effective Δn' for a tilted axis. You can add your own solid materials.

**From colour** (inverse calculation): the app draws every colour a birefringent sample can give with the microscope as it is set up (source, filter, analyzer angle, compensator plate), one row per order. Tap the colour you see and you get the retardation Γ, the thickness for the chosen material (d = Γ/Δn) and the birefringence for a known thickness (Δn = Γ/d). Other orders with a similar colour (CIELAB ΔE) are listed and circled, because the same tint comes back several times.

**Microscope** (shared by all tabs): the light source can be ideal white, halogen, a black body at any colour temperature (1500–12000 K), warm or cool white LEDs, blue, green or red LEDs or a sodium lamp, and a band-pass filter limits the emitted wavelengths to any range between 400 and 700 nm. The analyzer can be set at any angle from the polarizer (90° crossed, 0° parallel, or anything in between), and the sample can be removed to see the light through the polarizers alone. Colours, wedge and spectrum are computed with the spectrum of the chosen source. A compensator plate can be inserted between sample and analyzer: full-wave λ plate (first-order red, 550 nm), quarter-wave plate (137 nm) or a quartz wedge with adjustable retardation, with its slow axis at any angle, to find the sign of the birefringence and the slow axis.

The numbers (n_o, n_e, Δn, Γ, order, T) are given at a calculation wavelength λ: automatically 550 nm, the usual reference, when the light has a broad spectrum, and the centre of the light when it is nearly monochromatic (coloured LEDs, sodium, narrow filter) or the filter excludes 550 nm; it can also be set by hand with a slider.

Materials: 5CB, E7, MBBA, ZLI-1132 and a low-Δn mixture, from −20 to 150 °C. Above the clearing point the material turns isotropic and the birefringence disappears. The preset values are indicative.

**Your own materials**: "＋ New material…" in the list (or ✎ to start from the current one) lets you enter n_o and n_e at the wavelength and temperature where they were measured, the clearing point and, optionally, the Cauchy coefficients and the Haller exponent. They are saved on the phone and can be exported and imported as JSON from the ⋮ menu, in the same format as LC Optics Studio for Windows.

The interface is in English and Italian (it follows the phone language, and can be switched from the ⋮ menu). The app needs no permissions, collects no data and works offline ([privacy policy](https://cammello98.github.io/LCOpticsPocket/privacy.html), also linked from the ⋮ menu and the About window).

## How it works

Everything is in [`Fisica.java`](src/com/cammello98/lcopticspocket/Fisica.java), with no Android dependencies:

- refractive indices with Cauchy dispersion, and Haller's law for the temperature (mean index kept constant); Sellmeier formulas for the solid crystals (Ghosh, Malitson and Dodge, Dodge, Zelmon, Zernike, DeVore);
- Jones matrix propagation through a stack of birefringent layers (one per director orientation along the light path), followed by the compensator plate, whose retardation follows the dispersion of quartz;
- CIE 1931 colour matching functions (Wyman–Sloan–Shirley fit) to turn each transmitted spectrum, weighted by the emission of the light source (Planck's law for halogen and black body, Gaussian bands for LEDs and sodium), into an sRGB colour.

To be sure the port is right, [`test/Verifica.java`](test/Verifica.java) and [`test/verifica.py`](test/verifica.py) compute the same cases with this code and with the Python package of LC Optics Studio: indices, retardation, wedge colours, a TN cell, a custom material with its own reference wavelength, temperature and Haller exponent, and the four droplet configurations come out identical. The features that LC Optics Studio does not have are checked by [`test/Controlli.java`](test/Controlli.java) against exact formulas and tabulated values: the indices of the crystals, the λ and λ/4 plates (addition and subtraction of retardations, circular light), the tilted optic axis, Malus' law, the automatic choice of λ for each source, and the inverse calculation (the colour chart must match a cell of thickness Γ/Δn).

## Download

The APK is in [Releases](https://github.com/CAMMELLO98/LCOpticsPocket/releases). On the phone you have to allow installing apps from that source.

## Building

The app is built without Gradle or Android Studio, with the command-line SDK tools only (`build.sh`, run from Git Bash on Windows): aapt2 → javac → d8 → bundletool, which gives the `.aab` for Google Play and a universal APK from the same bundle. Paths to the JDK, the SDK and the signing key are set at the top of the script. Requirements: JDK 17, Android SDK platform 36 and build-tools 36, bundletool, Python with Pillow (for the launcher icon).

## Author

Lorenzo Fiorentini, PhD student in Information Engineering, Università Politecnica delle Marche.
