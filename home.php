<?php
require_once('../config/database.php');
session_name('user_session');
session_start();

// Fetch available vehicles with their brand names
$query = "
    SELECT v.*, vb.name as brand_name
    FROM vehicles v
    JOIN vehicle_brands vb ON v.brand_id = vb.id
    WHERE v.status = 'available'
    ORDER BY v.created_at DESC
";
$result = mysqli_query($conn, $query);
$vehicles = $result ? mysqli_fetch_all($result, MYSQLI_ASSOC) : [];

// Fetch pickup instructions from the database
$instructions = [];
$inst_result = mysqli_query($conn, "SELECT * FROM pickup_instructions ORDER BY id ASC");
if ($inst_result) {
    $instructions = mysqli_fetch_all($inst_result, MYSQLI_ASSOC);
}

// Contact form logic
$is_logged_in = isset($_SESSION['user_id']);
$contact_error = $contact_success = '';
if (isset($_POST['contact_submit'])) {
    if (!$is_logged_in) {
        // Do not process, handled by modal
    }
    // (If logged in, handle as in contact.php)
}
?>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>QuickTrip Car Rental - Welcome</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.1.3/dist/css/bootstrap.min.css" rel="stylesheet">
    <link href="https://cdn.jsdelivr.net/npm/remixicon@4.5.0/fonts/remixicon.css" rel="stylesheet">
    <link rel="stylesheet" href="style.css">
</head>
<body>
    <nav>
        <div class="nav__header">
            <a href="#" class="logo">
                <img src="image/logo.jpg" alt="QuickTrip Logo">
                <span>QuickTrip</span>
            </a>
            <div class="hamburger-menu">
                <span></span>
                <span></span>
                <span></span>
            </div>
        </div>
        <div class="nav__links">
            <a href="home.php"><i class="ri-home-line"></i> Home</a>
            <a href="#booking-section"><i class="ri-car-line"></i> Booking</a>
            <a href="#contact-section"><i class="ri-customer-service-line"></i> Contact Us</a>
            <a href="login.php" class="btn btn-orange-custom mx-2">Sign In</a>
            <a href="register.php" class="btn btn-orange-custom">Sign Up</a>
        </div>
    </nav>

    <header>
        <div class="header__container" id="home">
            <div class="header__content">
                <h1>
                    <span>WHEELS FOR</span>
                    <span>EVERY JOURNEY</span>
                </h1>
                <p class="section__description">
                    Welcome to QuickTrip Car Rental! We offer the latest models at the best prices. Whether for business or leisure, our fleet ensures a smooth, safe, and comfortable ride. Experience hassle-free rentals and top-notch service every time you travel with us.
                </p>
                <div class="mt-4 text-center">
                    <a href="login.php" class="btn btn-lg btn-orange-custom mx-2">Sign In</a>
                    <a href="register.php" class="btn btn-lg btn-orange-custom">Sign Up</a>
                </div>
            </div>
            <div class="header__image">
                <img src="image/car2.png" alt="Orange SUV" />
            </div>
        </div>
    </header>

    <div class="section__container mt-5">
        <h2 class="section-title">What You Need and Know to Pick Up the Car</h2>
        <div class="row g-4">
            <?php foreach($instructions as $inst): ?>
                <div class="col-md-4">
                    <div class="card h-100 text-center p-3 shadow instruction-card" style="cursor:pointer;">
                        <div class="mb-3">
                            <i class="<?= htmlspecialchars($inst['icon']) ?>" style="font-size:2.5rem;color:#D35400;"></i>
                        </div>
                        <h5 class="fw-bold"><?= htmlspecialchars($inst['title']) ?></h5>
                        <p class="text-black mb-2"><?= nl2br(htmlspecialchars($inst['front_description'] ?? '')) ?></p>
                        <div class="d-flex justify-content-center">
                            <button type="button" class="btn btn-sm btn-orange rounded-pill px-3" style="width:100px;" data-bs-toggle="modal" data-bs-target="#instructionModal<?= $inst['id'] ?>">
                                <i class="fas fa-eye"></i> See More
                            </button>
                        </div>
                    </div>
                </div>
                <!-- Modal for this instruction -->
                <div class="modal fade" id="instructionModal<?= $inst['id'] ?>" tabindex="-1" aria-labelledby="instructionModalLabel<?= $inst['id'] ?>" aria-hidden="true">
                  <div class="modal-dialog modal-dialog-centered">
                    <div class="modal-content">
                      <div class="modal-header">
                        <h5 class="modal-title" id="instructionModalLabel<?= $inst['id'] ?>">
                          <i class="<?= htmlspecialchars($inst['icon']) ?>" style="font-size:2rem;color:#D35400;"></i>
                          <?= htmlspecialchars($inst['title']) ?>
                        </h5>
                        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                      </div>
                      <div class="modal-body">
                        <p class="text-black fs-5 mb-0"><?= nl2br(htmlspecialchars($inst['description'])) ?></p>
                      </div>
                    </div>
                    </div>
                </div>
            <?php endforeach; ?>
            <?php if (empty($instructions)): ?>
                <div class="col-12 text-center text-muted">No instructions set by admin yet.</div>
            <?php endif; ?>
        </div>
    </div>

    <div class="section__container" id="booking-section">
        <h2 class="section-title">Available Vehicles</h2>
        <?php if(empty($vehicles)): ?>
            <div class="no-vehicles">
                <i class="ri-car-line"></i>
                <h3>No Vehicles Available</h3>
                <p>Check back later for new vehicles!</p>
            </div>
        <?php else: ?>
            <div class="row g-4">
                <?php foreach($vehicles as $vehicle): ?>
                    <div class="col-md-6 col-lg-4">
                        <div class="vehicle-card">
                            <div class="vehicle-image-container">
                                <?php if(!empty($vehicle['image'])): ?>
                                    <img src="../<?= htmlspecialchars($vehicle['image']) ?>" class="vehicle-image" alt="<?= htmlspecialchars($vehicle['brand_name'] . ' ' . $vehicle['model']) ?>">
                                <?php else: ?>
                                    <img src="../uploads/vehicles/default-car.jpg" class="vehicle-image" alt="Default vehicle image">
                                <?php endif; ?>
                            </div>
                            <div class="card-body">
                                <h5 class="vehicle-title">
                                    <?= htmlspecialchars($vehicle['brand_name'] . ' ' . $vehicle['model']) ?>
                                </h5>
                                <ul class="vehicle-features">
                                    <li><i class="ri-calendar-line"></i> <span>Year: <?= $vehicle['year'] ?></span></li>
                                    <li><i class="ri-fingerprint-line"></i> <span>Reg: <?= htmlspecialchars($vehicle['registration_number']) ?></span></li>
                                    <?php if(!empty($vehicle['specifications'])): ?>
                                    <li><i class="ri-settings-3-line"></i> <span><?= htmlspecialchars($vehicle['specifications']) ?></span></li>
                                    <?php endif; ?>
                                    <li><i class="ri-money-dollar-circle-line"></i> <span class="vehicle-price">₱<?= number_format($vehicle['daily_rate'], 2) ?></span> per day</li>
                                </ul>
                                <?php if ($is_logged_in): ?>
                                    <a href="book_vehicle.php?id=<?= $vehicle['id'] ?>" class="btn btn-primary book-now-btn">
                                        <i class="ri-calendar-check-line"></i> Book Now
                                    </a>
                                <?php else: ?>
                                    <button type="button" class="btn btn-primary book-now-btn show-login-modal">
                                        <i class="ri-calendar-check-line"></i> Book Now
                                    </button>
                                <?php endif; ?>
                            </div>
                        </div>
                    </div>
                <?php endforeach; ?>
            </div>
        <?php endif; ?>
    </div>

    <div class="section__container mt-5" id="contact-section">
        <div class="contact-form">
            <h2 style="color: #000;" class="contact-title">
                <i class="ri-customer-service-2-line"></i> Contact Us
            </h2>
            <?php if($contact_success): ?>
                <div class="alert alert-success">
                    <?= $contact_success ?>
                </div>
            <?php endif; ?>
            <?php if($contact_error): ?>
                <div class="alert alert-danger">
                    <?= $contact_error ?>
                </div>
            <?php endif; ?>
            <form method="POST" action="" id="contactForm">
                <div class="mb-3">
                    <label for="contact_name" class="form-label">Name</label>
                    <input type="text" class="form-control" id="contact_name" name="contact_name" value="<?= $is_logged_in ? htmlspecialchars($_SESSION['user_name'] ?? '') : '' ?>" <?= $is_logged_in ? 'readonly' : '' ?> required>
                </div>
                <div class="mb-3">
                    <label for="contact_email" class="form-label">Email</label>
                    <input type="email" class="form-control" id="contact_email" name="contact_email" value="<?= $is_logged_in ? htmlspecialchars($_SESSION['user_email'] ?? '') : '' ?>" <?= $is_logged_in ? 'readonly' : '' ?> required>
                </div>
                <div class="mb-3">
                    <label for="contact_subject" class="form-label">Subject</label>
                    <input type="text" class="form-control" id="contact_subject" name="contact_subject" required>
                </div>
                <div class="mb-3">
                    <label for="contact_message" class="form-label">Message</label>
                    <textarea class="form-control" id="contact_message" name="contact_message" rows="5" required></textarea>
                </div>
                <?php if ($is_logged_in): ?>
                    <button type="submit" name="contact_submit" class="btn btn-primary">
                        <i class="ri-send-plane-fill"></i> Send Message
                    </button>
                <?php else: ?>
                    <button type="button" class="btn btn-primary show-login-modal">
                        <i class="ri-send-plane-fill"></i> Send Message
                    </button>
                <?php endif; ?>
            </form>
        </div>
    </div>

    <!-- Login/Signup Modal -->
    <div class="modal fade" id="loginModal" tabindex="-1" aria-labelledby="loginModalLabel" aria-hidden="true">
      <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content">
          <div class="modal-header">
            <h5 class="modal-title" id="loginModalLabel">Sign In or Sign Up Required</h5>
            <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
          </div>
          <div class="modal-body text-center">
            <p>You need to sign in or sign up to book a vehicle or send a message.</p>
            <a href="login.php" class="btn btn-orange-custom mx-2">Sign In</a>
            <a href="register.php" class="btn btn-orange-custom mx-2">Sign Up</a>
          </div>
        </div>
      </div>
    </div>

    <footer class="footer bg-dark text-white mt-5 pt-5 pb-4">
        <div class="container">
            <div class="row">
                <div class="col-md-4 mb-4">
                    <h5><i class="ri-map-pin-fill" style="color:#D35400;"></i> Location</h5>
                    <p>123 Main Street, City, Country</p>
                    <p><i class="ri-phone-fill" style="color:#D35400;"></i> <strong>Contact Number:</strong> 0912-345-6789</p>
                    <p><i class="ri-calendar-schedule-fill" style="color:#D35400;"></i> <strong>Office Hours:</strong> 8:00 AM - 6:00 PM</p>
                </div>
                <div class="col-md-4 mb-4">
                    <h5>Connect with Us</h5>
                    <ul class="list-unstyled d-flex gap-3">
                        <li><a href="#" target="_blank" class="text-white fs-4"><i class="ri-facebook-circle-fill" style="color:#D35400;"></i></a></li>
                        <li><a href="#" target="_blank" class="text-white fs-4"><i class="ri-linkedin-fill" style="color:#D35400;"></i></a></li>
                        <li><a href="#" target="_blank" class="text-white fs-4"><i class="ri-instagram-line" style="color:#D35400;"></i></a></li>
                    </ul>
                </div>
                <div class="col-md-4 mb-4">
                    <h5><i class="ri-mail-fill" style="color:#D35400;"></i> Email</h5>
                    <p>info@quicktrip.com</p>
                </div>
            </div>
            <div class="text-center mt-3">
                <small>&copy; <?= date('Y') ?> QuickTrip Car Rental. All rights reserved.</small>
            </div>
        </div>
    </footer>
    <style>
        .btn-orange {
            background-color: #D35400;
            color: #fff;
            border: none;
            width: 100px;
            text-align: center;
        }
        .btn-orange:hover, .btn-orange:focus {
            background-color: #b34700;
            color: #fff;
        }
        .footer a:hover {
            color: #D35400 !important;
            text-decoration: none;
        }
        .footer ul {
            padding-left: 0;
        }
        .footer ul li {
            list-style: none;
        }
        .btn-orange-custom {
            background-color: #f7a36c !important;
            color: #fff !important;
            border: none !important;
        }
        .btn-orange-custom:hover, .btn-orange-custom:focus {
            background-color: #e88a3c !important;
            color: #fff !important;
        }
    </style>
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.1.3/dist/js/bootstrap.bundle.min.js"></script>
    <script>
        const hamburgerMenu = document.querySelector('.hamburger-menu');
        const navLinks = document.querySelector('.nav__links');
        hamburgerMenu.addEventListener('click', () => {
            hamburgerMenu.classList.toggle('active');
            navLinks.classList.toggle('active');
        });
        document.addEventListener('click', (e) => {
            if (!hamburgerMenu.contains(e.target) && !navLinks.contains(e.target)) {
                hamburgerMenu.classList.remove('active');
                navLinks.classList.remove('active');
            }
        });

        // Show login/signup modal for not-logged-in actions
        document.querySelectorAll('.show-login-modal').forEach(btn => {
            btn.addEventListener('click', function(e) {
                e.preventDefault();
                var loginModal = new bootstrap.Modal(document.getElementById('loginModal'));
                loginModal.show();
            });
        });
        // Prevent contact form submit if not logged in
        <?php if (!$is_logged_in): ?>
        document.getElementById('contactForm').addEventListener('submit', function(e) {
            e.preventDefault();
            var loginModal = new bootstrap.Modal(document.getElementById('loginModal'));
            loginModal.show();
        });
        <?php endif; ?>
    </script>
</body>
</html> 
