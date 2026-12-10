# LC Optics Pocket

The Android version of LC Optics Studio (for Windows, on the Microsoft Store): what liquid crystals, birefringent crystals and films look like under the polarizing microscope, computed on the phone, and the way back from an observed colour to thickness and birefringence.

![LC Optics Pocket](docs/immagine_evidenza.png)

I wanted something I could open in the lab without a laptop, to check quickly which colour to expect from a cell or what a droplet configuration should look like. So I ported the physics of the desktop simulator to plain Java and wrapped it in a small Android app.

## What it does

**Cell**: a liquid crystal layer between two glass plates, between polarizers. You choose material, temperature, thickness, director angle, twist (up to a 90° TN cell) and the tilt of the director out of the plane (the same across the whole thickness, up to 90° = homeotropic), and you get the interference colour, n_o, n_e, Δn and the effective Δn' when tilted, the retardation Γ, the order and the transmission at the calculation wavelength, the transmission of the whole source light, a warning when the temperature is below the melting point (the material would be crystalline), plus a 0–20 µm wedge (Michel-Lévy chart) and the transmitted spectrum.

**Droplet**: a nematic droplet in an isotropic liquid, in radial, pre-radial, bipolar or escaped radial configuration. Diameter, axis and stage rotation can be changed, and the image is recomputed in a background thread. The status line also gives n_o and Δn at the calculation wavelength and the largest retardation the droplet can give (Γ ≤ Δn·d) with its order.

**Solids**: more than 40 uniaxial materials. Optical crystals with their Sellmeier dispersion (quartz, calcite, sapphire, MgF₂, LiNbO₃, KDP, ADP, BBO, YVO₄, TeO₂, rutile, BaTiO₃, ZnO, AlN, SiC 4H, BeO, LaF₃, YLF, scheelite, wulfenite) or Cauchy fits (LiTaO₃), minerals with typical values (ice, apatite, zircon, tourmaline, beryl, nepheline, brucite, dolomite, magnesite, rhodochrosite, siderite, nitratine, cassiterite, anatase), and sheets or films that behave like uniaxial plates (muscovite mica, gypsum, stretched PET, cellophane, adhesive tape). Thickness from 0.1 µm to 1 mm (30 µm thin section by default; tap the value to type it), optic axis turned in the plane and tilted out of it, with the sign of the birefringence and the effective Δn' for a tilted axis. Thick plates reach retardations of tens of thousands of nm: the spectral step is then reduced to 40000/Γ nm so that the dense fringes are sampled properly and the colour fades to the high-order white instead of aliasing into false tints. The information line gives Δn at the calculation wavelength, the dispersion (Sellmeier or Cauchy) and the typical thickness of the material. You can add your own solid materials.

**From colour** (inverse calculation): you pick the sample material from a single list (liquid crystals, with their temperature, and solids) or create one from its known indices, and the app draws every colour a birefringent sample can give with the microscope as it is set up (source, analyzer angle, plates), one row per order. Tap the colour you see and you get the retardation Γ, the thickness for the chosen material (d = Γ/Δn) and the birefringence for a known thickness (Δn = Γ/d). Other orders with a similar colour (CIELAB ΔE) are listed and circled, because the same tint comes back several times. The ✎ button next to the list edits the chosen material.

**Microscope** (shared by all tabs): the light source can be ideal white, halogen, a black body at any colour temperature (1500–12000 K), warm or cool white LEDs, blue, green, red, amber or cyan LEDs, a sodium lamp, daylight (CIE D65), a xenon arc, a mercury vapour lamp, a tri-phosphor fluorescent tube, or a laser / monochromatic line at any wavelength between 400 and 700 nm. With "＋ Custom spectrum…" you can type, paste or import (CSV/TXT, e.g. exported from a spectrometer) the emission spectrum of your own lamp as "λ (nm), relative intensity" lines; it is interpolated linearly and saved on the phone. A custom spectrum is also the way to simulate a lamp with a coloured or interference filter. The analyzer can be set at any angle from the polarizer (90° crossed, 0° parallel, or anything in between), and the sample can be removed to see the light through the polarizers alone. Colours, wedge and spectrum are computed with the spectrum of the chosen source. A plate can be inserted between polarizer and sample and another (the compensator) between sample and analyzer: full-wave λ plate (first-order red, 550 nm), quarter-wave plate (137 nm) or a quartz wedge with adjustable retardation, each with its slow axis at any angle, to find the sign of the birefringence and the slow axis. A switch turns the polarizers into crossed circular polarizers (λ/4 plates at +45° and −45°): the brightness then depends only on the retardation, not on the orientation of the sample, and the Maltese cross of the droplets disappears.

The numbers (n_o, n_e, Δn, Γ, order, T) are given at a calculation wavelength λ chosen automatically: 550 nm, the usual reference, when the light has a broad spectrum, and the centre of the light when it is nearly monochromatic (coloured LEDs, sodium, laser) or does not contain 550 nm. To work at a given wavelength, choose the laser at that λ.

Materials: 5CB, E7, MBBA, ZLI-1132, a low-Δn mixture, PCH5, E44 and MLC-6241-000 (the last three from the Cauchy fits of Li, Wen, Gauza, Lu and Wu, J. Display Technol. 1, 51, 2005), from −20 to 150 °C. Above the clearing point the material turns isotropic and the birefringence disappears; below the melting point (5CB 22.5 °C, MBBA 21 °C, PCH5 30 °C) the app warns that the material would be crystalline. The preset values are indicative.

**Your own materials**: "＋ New material…" in the list (or ✎ to start from the current one) lets you enter n_o and n_e at the wavelength and temperature where they were measured, the clearing point and, optionally, the melting point, the Cauchy coefficients and the Haller exponent. They are saved on the phone and can be exported and imported as JSON from the ⋮ menu, in the same format as LC Optics Studio for Windows.

The interface is in English and Italian (it follows the phone language, and can be switched from the ⋮ menu). The app needs no permissions, collects no data and works offline ([privacy policy](https://cammello98.github.io/LCOpticsPocket/privacy.html), also linked from the ⋮ menu and the About window).

## How it works

Everything is in [`Fisica.java`](src/com/cammello98/lcopticspocket/Fisica.java), with no Android dependencies:

- refractive indices with Cauchy dispersion, and Haller's law for the temperature (mean index kept constant); Sellmeier formulas for the solid crystals (Ghosh, Malitson and Dodge, Dodge, Zelmon, Zernike, DeVore, Eimerl, Shi, Uchida, Wemple, Bond, Pastrňák, Wang, Edwards and White, Laiho, Barnes and Gettemy, as collected on refractiveindex.info);
- Jones matrix propagation: polarizer, optional lower plate, a stack of birefringent layers (one per director orientation along the light path), optional compensator plate, analyzer; the plates follow the dispersion of quartz;
- CIE 1931 colour matching functions (Wyman–Sloan–Shirley fit) to turn each transmitted spectrum, weighted by the emission of the light source (Planck's law for halogen, black body and xenon, the tabulated CIE D65 illuminant, Gaussian bands and lines for LEDs, sodium, mercury, fluorescent tube and laser, or the user's spectrum), into an sRGB colour.

To be sure the port is right, [`test/Verifica.java`](test/Verifica.java) and [`test/verifica.py`](test/verifica.py) compute the same cases with this code and with the Python package of LC Optics Studio: indices, retardation, wedge colours, a TN cell, a custom material with its own reference wavelength, temperature and Haller exponent, and the four droplet configurations come out identical. The features that LC Optics Studio does not have are checked by [`test/Controlli.java`](test/Controlli.java) against exact formulas and tabulated values: the indices of the crystals, the λ and λ/4 plates (addition and subtraction of retardations, circular light), the tilted optic axis, Malus' law, the automatic choice of λ for each source, and the inverse calculation (the colour chart must match a cell of thickness Γ/Δn). Since 1.4 they also check the lower plate, the crossed circular polarizers (T = sin²(πΓ/λ) at any azimuth at 550 nm, dark without sample), the homeotropic cell, the laser, D65 and custom sources, the new crystals (BBO, YVO₄, ADP, TeO₂) and the adaptive spectral step for a 1 mm quartz plate. Since 2.0 they also check the melting points.

## Download

The APK is in [Releases](https://github.com/CAMMELLO98/LCOpticsPocket/releases). On the phone you have to allow installing apps from that source.

## Building

The app is built without Gradle or Android Studio, with the command-line SDK tools only (`build.sh`, run from Git Bash on Windows): aapt2 → javac → d8 → bundletool, which gives the `.aab` for Google Play and a universal APK from the same bundle. Paths to the JDK, the SDK and the signing key are set at the top of the script. `sh build.sh` (or `sh build.sh base`) builds the app described here. The Google Play editions with the 3D polarizing microscope (the free one with the basic microscope and LC Optics Pocket Pro) are built from code that is not part of this repository. Requirements: JDK 17, Android SDK platform 36 and build-tools 36, bundletool, Python with Pillow (for the launcher icon).

## Author

Lorenzo Fiorentini, PhD student in Information Engineering, Università Politecnica delle Marche.
